package io.metersphere.bug.service;

import io.metersphere.bug.domain.Bug;
import io.metersphere.bug.domain.BugRelationCase;
import io.metersphere.bug.mapper.BugMapper;
import io.metersphere.bug.mapper.BugRelationCaseMapper;
import io.metersphere.functional.domain.FunctionalCase;
import io.metersphere.functional.mapper.FunctionalCaseMapper;
import io.metersphere.plan.domain.TestPlan;
import io.metersphere.plan.mapper.TestPlanMapper;
import io.metersphere.project.domain.Project;
import io.metersphere.project.mapper.ProjectMapper;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.utils.SessionUtils;
import org.apache.shiro.authz.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static io.metersphere.sdk.constants.PermissionConstants.FUNCTIONAL_CASE_READ_ADD;
import static io.metersphere.sdk.constants.PermissionConstants.PROJECT_BUG_UPDATE;
import static io.metersphere.sdk.constants.PermissionConstants.TEST_PLAN_READ_EXECUTE;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BugRelateCaseCommonServiceTests {

    private final BugRelationCaseMapper relationMapper = mock(BugRelationCaseMapper.class);
    private final BugRelationCase relation = new BugRelationCase();
    private final BugRelateCaseCommonService service = new BugRelateCaseCommonService();

    @BeforeEach
    void setUp() {
        BugMapper bugMapper = mock(BugMapper.class);
        FunctionalCaseMapper caseMapper = mock(FunctionalCaseMapper.class);
        TestPlanMapper planMapper = mock(TestPlanMapper.class);
        ProjectMapper projectMapper = mock(ProjectMapper.class);
        ReflectionTestUtils.setField(service, "bugRelationCaseMapper", relationMapper);
        ReflectionTestUtils.setField(service, "bugMapper", bugMapper);
        ReflectionTestUtils.setField(service, "functionalCaseMapper", caseMapper);
        ReflectionTestUtils.setField(service, "testPlanMapper", planMapper);
        ReflectionTestUtils.setField(service, "projectMapper", projectMapper);

        relation.setId("relation");
        relation.setBugId("bug");
        relation.setCaseId("case");
        when(relationMapper.selectByPrimaryKey("relation")).thenReturn(relation);

        Bug bug = new Bug();
        bug.setProjectId("bug-project");
        when(bugMapper.selectByPrimaryKey("bug")).thenReturn(bug);
        FunctionalCase functionalCase = new FunctionalCase();
        functionalCase.setProjectId("case-project");
        when(caseMapper.selectByPrimaryKey("case")).thenReturn(functionalCase);
        TestPlan plan = new TestPlan();
        plan.setProjectId("plan-project");
        when(planMapper.selectByPrimaryKey("plan")).thenReturn(plan);

        for (String projectId : List.of("bug-project", "case-project", "plan-project")) {
            Project project = new Project();
            project.setId(projectId);
            project.setOrganizationId("organization");
            when(projectMapper.selectByPrimaryKey(projectId)).thenReturn(project);
        }
    }

    @ParameterizedTest
    @CsvSource({
            PROJECT_BUG_UPDATE + ", bug-project, plan, FUNCTIONAL",
            FUNCTIONAL_CASE_READ_ADD + ", case-project, , FUNCTIONAL",
            TEST_PLAN_READ_EXECUTE + ", plan-project, plan, API"
    })
    void checksTheProjectThatOwnsTheLinkForEachAction(String permission, String targetProject, String planId, String caseType) {
        relation.setCaseType(caseType);
        relation.setTestPlanId(planId);
        relation.setTestPlanCaseId(planId == null ? null : "plan-case");

        try (var sessions = mockStatic(SessionUtils.class); var messages = mockStatic(Translator.class)) {
            sessions.when(() -> SessionUtils.hasPermission("organization", "other-project", permission)).thenReturn(true);
            assertThrows(UnauthorizedException.class, () -> service.unRelate("relation", permission));
            verify(relationMapper, never()).deleteByPrimaryKey("relation");

            sessions.when(() -> SessionUtils.hasPermission("organization", targetProject, permission)).thenReturn(true);
            service.unRelate("relation", permission);
            verify(relationMapper).deleteByPrimaryKey("relation");
        }
    }

    @ParameterizedTest
    @CsvSource({
            FUNCTIONAL_CASE_READ_ADD + ", plan, FUNCTIONAL",
            FUNCTIONAL_CASE_READ_ADD + ", , API",
            TEST_PLAN_READ_EXECUTE + ", , FUNCTIONAL"
    })
    void rejectsIncompatibleRelationTypes(String permission, String planId, String caseType) {
        relation.setCaseType(caseType);
        relation.setTestPlanId(planId);
        relation.setTestPlanCaseId(planId == null ? null : "plan-case");
        try (var sessions = mockStatic(SessionUtils.class); var messages = mockStatic(Translator.class)) {
            assertThrows(UnauthorizedException.class, () -> service.unRelate("relation", permission));
            sessions.verifyNoInteractions();
            verify(relationMapper, never()).deleteByPrimaryKey("relation");
        }
    }
}
