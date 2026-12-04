package io.metersphere.functional.service;

import io.metersphere.functional.domain.FunctionalCase;
import io.metersphere.functional.domain.FunctionalCaseDemand;
import io.metersphere.functional.domain.FunctionalCaseDemandExample;
import io.metersphere.functional.mapper.FunctionalCaseDemandMapper;
import io.metersphere.functional.mapper.FunctionalCaseMapper;
import io.metersphere.project.domain.Project;
import io.metersphere.project.mapper.ProjectMapper;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.utils.SessionUtils;
import org.apache.shiro.authz.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.stream.Collectors;

import static io.metersphere.sdk.constants.PermissionConstants.FUNCTIONAL_CASE_READ_UPDATE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class FunctionalCaseDemandServiceTests {

    private final FunctionalCaseDemandMapper demandMapper = mock(FunctionalCaseDemandMapper.class);
    private final FunctionalCaseMapper caseMapper = mock(FunctionalCaseMapper.class);
    private final ProjectMapper projectMapper = mock(ProjectMapper.class);
    private final FunctionalCaseDemandService service = new FunctionalCaseDemandService();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "functionalCaseDemandMapper", demandMapper);
        ReflectionTestUtils.setField(service, "functionalCaseMapper", caseMapper);
        ReflectionTestUtils.setField(service, "projectMapper", projectMapper);

        FunctionalCaseDemand demand = new FunctionalCaseDemand();
        demand.setCaseId("case");
        demand.setDemandId("demand");
        demand.setDemandPlatform("platform");
        FunctionalCase functionalCase = new FunctionalCase();
        functionalCase.setProjectId("project");
        Project project = new Project();
        project.setId("project");
        project.setOrganizationId("organization");
        when(demandMapper.selectByPrimaryKey("link")).thenReturn(demand);
        when(caseMapper.selectByPrimaryKey("case")).thenReturn(functionalCase);
        when(projectMapper.selectByPrimaryKey("project")).thenReturn(project);
    }

    @Test
    void deniesUnlinkWithoutPermissionInOwningProject() {
        try (var sessions = mockStatic(SessionUtils.class); var messages = mockStatic(Translator.class)) {
            sessions.when(() -> SessionUtils.hasPermission("other-organization", "other-project", FUNCTIONAL_CASE_READ_UPDATE)).thenReturn(true);
            messages.when(() -> Translator.get("check_owner_case")).thenReturn("没有权限");

            assertThrows(UnauthorizedException.class, () -> service.deleteDemand("link"));
        }

        verify(demandMapper).selectByPrimaryKey("link");
        verifyNoMoreInteractions(demandMapper);
    }

    @Test
    void unlinksAuthorizedDemandsAndOnlyPromotesChildrenInSameCaseAndPlatform() {
        FunctionalCaseDemand localDemand = new FunctionalCaseDemand();
        localDemand.setCaseId("case");
        when(demandMapper.selectByPrimaryKey("local-link")).thenReturn(localDemand);

        try (var sessions = mockStatic(SessionUtils.class)) {
            sessions.when(() -> SessionUtils.hasPermission("organization", "project", FUNCTIONAL_CASE_READ_UPDATE)).thenReturn(true);

            service.deleteDemand("link");
            service.deleteDemand("local-link");
        }

        var changes = ArgumentCaptor.forClass(FunctionalCaseDemand.class);
        var example = ArgumentCaptor.forClass(FunctionalCaseDemandExample.class);
        verify(demandMapper).updateByExampleSelective(changes.capture(), example.capture());
        assertEquals(Boolean.FALSE, changes.getValue().getWithParent());
        var criteria = example.getValue().getOredCriteria();
        assertEquals(1, criteria.size());
        assertEquals(Map.of("case_id =", "case", "demand_platform =", "platform", "parent =", "demand"),
                criteria.getFirst().getAllCriteria().stream()
                        .collect(Collectors.toMap(FunctionalCaseDemandExample.Criterion::getCondition, FunctionalCaseDemandExample.Criterion::getValue)));
        verify(demandMapper).deleteByPrimaryKey("link");
        verify(demandMapper).deleteByPrimaryKey("local-link");
    }
}
