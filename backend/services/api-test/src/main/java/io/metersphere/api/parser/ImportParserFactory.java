package io.metersphere.api.parser;

import io.metersphere.api.constants.ApiImportPlatform;
import io.metersphere.api.parser.api.dataimport.*;
import org.apache.commons.lang3.Strings;

public class ImportParserFactory {
    public static ApiDefinitionImportParser<?> getApiDefinitionImportParser(String platform) {
        if (Strings.CI.equals(ApiImportPlatform.Swagger3.name(), platform)) {
            return new Swagger3ParserApiDefinition();
        } else if (Strings.CI.equals(ApiImportPlatform.Postman.name(), platform)) {
            return new PostmanParserApiDefinition();
        } else if (Strings.CI.equals(ApiImportPlatform.MeterSphere.name(), platform)) {
            return new MetersphereParserApiDefinition();
        } else if (Strings.CI.equals(ApiImportPlatform.Har.name(), platform)) {
            return new HarParserApiDefinition();
        } else if (Strings.CI.equals(ApiImportPlatform.Jmeter.name(), platform)) {
            return new JmeterParserApiDefinition();
        }
        return null;
    }

    public static ApiScenarioImportParser getApiScenarioImportParser(String platform) {
        if (Strings.CI.equals(ApiImportPlatform.MeterSphere.name(), platform)) {
            return new MetersphereParserApiScenario();
        } else if (Strings.CI.equals(ApiImportPlatform.Jmeter.name(), platform)) {
            return new JmeterParserApiScenario();
        } else if (Strings.CI.equals(ApiImportPlatform.Har.name(), platform)) {
            return new HarParserApiScenario();
        }
        return null;
    }
}