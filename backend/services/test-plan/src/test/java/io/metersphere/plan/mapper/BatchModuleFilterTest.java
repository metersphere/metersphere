package io.metersphere.plan.mapper;

import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.scripting.xmltags.XMLLanguageDriver;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Node;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import java.io.InputStream;
import java.io.StringWriter;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class BatchModuleFilterTest {

    @ParameterizedTest
    @CsvSource({
            "ExtTestPlanApiCaseMapper, a, project1_root, case-root",
            "ExtTestPlanApiScenarioMapper, api_scenario, project1_root, case-root",
            "ExtTestPlanApiCaseMapper, a, child, case-child",
            "ExtTestPlanApiScenarioMapper, api_scenario, child, case-child"
    })
    void selectsResourcesFromTheRequestedModule(String mapper, String alias, String moduleId,
                                                String expectedId) throws Exception {
        String script = "<script>SELECT id FROM resources " + alias + " WHERE 1 = 1 "
                + readModuleFilter(mapper) + "</script>";
        BoundSql query = new XMLLanguageDriver().createSqlSource(new Configuration(), script, Map.class)
                .getBoundSql(Map.of("request", Map.of("moduleIds", List.of(moduleId))));

        try (var connection = DriverManager.getConnection("jdbc:h2:mem:;MODE=MySQL");
             var setup = connection.createStatement()) {
            setup.execute("CREATE TABLE resources (id VARCHAR(30), module_id VARCHAR(30), project_id VARCHAR(30))");
            setup.execute("""
                    INSERT INTO resources VALUES
                        ('case-root', 'root', 'project1'),
                        ('other-root', 'root', 'project2'),
                        ('case-child', 'child', 'project1')
                    """);

            try (var statement = connection.prepareStatement(query.getSql())) {
                for (int index = 0; index < query.getParameterMappings().size(); index++) {
                    String property = query.getParameterMappings().get(index).getProperty();
                    statement.setObject(index + 1, query.getAdditionalParameter(property));
                }
                try (var rows = statement.executeQuery()) {
                    List<String> ids = new ArrayList<>();
                    while (rows.next()) {
                        ids.add(rows.getString("id"));
                    }
                    assertEquals(List.of(expectedId), ids);
                }
            }
        }
    }

    private String readModuleFilter(String mapper) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        try (InputStream xml = getClass().getResourceAsStream(mapper + ".xml")) {
            assertNotNull(xml, mapper);
            var document = factory.newDocumentBuilder().parse(xml);
            var xpath = XPathFactory.newInstance().newXPath();
            var filter = (Node) xpath.evaluate(
                    "/mapper/sql[@id='queryWhereConditionByBatchQueryRequest']/if[starts-with(@test, 'request.moduleIds')]",
                    document, XPathConstants.NODE);
            assertNotNull(filter, mapper);
            var output = new StringWriter();
            var transformer = TransformerFactory.newInstance().newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            transformer.transform(new DOMSource(filter), new StreamResult(output));
            return output.toString();
        }
    }
}
