package io.metersphere.project.service;

import io.metersphere.project.domain.Project;
import io.metersphere.project.mapper.ProjectMapper;
import io.metersphere.sdk.constants.InternalUserRole;
import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.TemplateScene;
import io.metersphere.sdk.constants.TemplateScopeType;
import io.metersphere.sdk.constants.UserRoleScope;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.domain.CustomField;
import io.metersphere.system.domain.CustomFieldExample;
import io.metersphere.system.domain.CustomFieldOption;
import io.metersphere.system.domain.TemplateCustomFieldExample;
import io.metersphere.system.domain.UserRole;
import io.metersphere.system.domain.UserRolePermission;
import io.metersphere.system.domain.UserRoleRelation;
import io.metersphere.system.dto.sdk.SessionUser;
import io.metersphere.system.dto.sdk.request.CustomFieldOptionRequest;
import io.metersphere.system.dto.sdk.request.CustomFieldUpdateRequest;
import io.metersphere.system.dto.user.UserDTO;
import io.metersphere.system.dto.user.UserRoleResourceDTO;
import io.metersphere.system.mapper.CustomFieldMapper;
import io.metersphere.system.mapper.TemplateCustomFieldMapper;
import io.metersphere.system.security.realm.LocalRealm;
import io.metersphere.system.service.BaseCustomFieldOptionService;
import io.metersphere.system.service.BaseOrganizationParameterService;
import io.metersphere.system.service.PermissionCheckService;
import io.metersphere.system.service.UserLoginService;
import io.metersphere.system.utils.ServiceUtils;
import io.metersphere.system.utils.SessionUtils;
import org.apache.shiro.authz.UnauthorizedException;
import org.apache.shiro.session.mgt.SimpleSession;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static io.metersphere.project.enums.result.ProjectResultCode.PROJECT_TEMPLATE_PERMISSION;
import static io.metersphere.sdk.constants.PermissionConstants.PROJECT_TEMPLATE_ADD;
import static io.metersphere.sdk.constants.PermissionConstants.PROJECT_TEMPLATE_DELETE;
import static io.metersphere.sdk.constants.PermissionConstants.PROJECT_TEMPLATE_READ;
import static io.metersphere.sdk.constants.PermissionConstants.PROJECT_TEMPLATE_UPDATE;
import static io.metersphere.system.controller.handler.result.CommonResultCode.INTERNAL_CUSTOM_FIELD_PERMISSION;
import static io.metersphere.system.controller.handler.result.MsHttpResultCode.NOT_FOUND;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ProjectCustomFieldServiceTests {
    private static final String CURRENT_PROJECT = "project-a";
    private static final String TARGET_PROJECT = "project-b";
    private static final String TARGET_ORG = "organization-b";
    private static final String FIELD_ID = "field";
    private static final String SCENE = TemplateScene.FUNCTIONAL.name();
    private static final String TEMPLATE_KEY = "template-key";
    private static final String[] TEMPLATE_PERMISSIONS = {
            PROJECT_TEMPLATE_READ, PROJECT_TEMPLATE_ADD, PROJECT_TEMPLATE_UPDATE, PROJECT_TEMPLATE_DELETE
    };

    private final ProjectMapper projects = mock(ProjectMapper.class);
    private final CustomFieldMapper fields = mock(CustomFieldMapper.class);
    private final BaseCustomFieldOptionService fieldOptions = mock(BaseCustomFieldOptionService.class);
    private final TemplateCustomFieldMapper templateFields = mock(TemplateCustomFieldMapper.class);
    private final BaseOrganizationParameterService parameters = mock(BaseOrganizationParameterService.class);
    private final UserLoginService users = mock(UserLoginService.class);
    private final ProjectCustomFieldService service = new ProjectCustomFieldService();
    private final ProjectCustomFieldLogService logs = new ProjectCustomFieldLogService();
    private final CustomField field = new CustomField();
    private MockedStatic<CommonBeanFactory> beans;
    private MockedStatic<Translator> translator;

    @BeforeEach
    void setUp() {
        beans = mockStatic(CommonBeanFactory.class);
        beans.when(() -> CommonBeanFactory.getBean(ProjectMapper.class)).thenReturn(projects);
        translator = mockStatic(Translator.class);
        translator.when(() -> Translator.get("check_owner_case")).thenReturn("无权操作");
        ReflectionTestUtils.setField(service, "customFieldMapper", fields);
        ReflectionTestUtils.setField(service, "baseCustomFieldOptionService", fieldOptions);
        ReflectionTestUtils.setField(service, "templateCustomFieldMapper", templateFields);
        ReflectionTestUtils.setField(service, "baseOrganizationParameterService", parameters);
        ReflectionTestUtils.setField(service, "userLoginService", users);
        PermissionCheckService permissionCheckService = new PermissionCheckService();
        ReflectionTestUtils.setField(permissionCheckService, "userLoginService", users);
        ReflectionTestUtils.setField(service, "permissionCheckService", permissionCheckService);
        ReflectionTestUtils.setField(logs, "projectCustomFieldService", service);

        Project project = new Project();
        project.setId(TARGET_PROJECT);
        project.setOrganizationId(TARGET_ORG);
        when(projects.selectByPrimaryKey(TARGET_PROJECT)).thenReturn(project);
        field.setId(FIELD_ID);
        field.setScopeId(TARGET_PROJECT);
        field.setScopeType(TemplateScopeType.PROJECT.name());
        field.setScene(SCENE);
        field.setName("字段");
        field.setInternal(false);
        when(fields.selectByPrimaryKey(FIELD_ID)).thenReturn(field);
        when(parameters.getOrgTemplateEnableKeyByScene(SCENE)).thenReturn(TEMPLATE_KEY);
    }

    @AfterEach
    void tearDown() {
        translator.close();
        beans.close();
        SessionUtils.clearCurrentOrganizationId();
        SessionUtils.clearCurrentProjectId();
        ThreadContext.unbindSubject();
        ServiceUtils.clearResourceName();
    }

    @Test
    void deniesOperationsWhenOnlyTheCurrentProjectGrantsPermission() {
        bindUser(CURRENT_PROJECT, false);
        LocalRealm realm = new LocalRealm();
        for (String permission : TEMPLATE_PERMISSIONS) {
            assertTrue(realm.isPermitted(null, permission));
        }

        assertThrows(UnauthorizedException.class, () -> service.list(TARGET_PROJECT, SCENE));
        assertThrows(UnauthorizedException.class, () -> service.getCustomFieldDTOWithCheck(FIELD_ID));
        assertThrows(UnauthorizedException.class, () -> service.add(draft(TARGET_PROJECT), null));
        assertThrows(UnauthorizedException.class, () -> service.update(draft(CURRENT_PROJECT), null));
        assertThrows(UnauthorizedException.class, () -> service.delete(FIELD_ID));
        verify(fields, times(3)).selectByPrimaryKey(FIELD_ID);
        verifyNoMoreInteractions(fields);
        verifyNoInteractions(parameters, fieldOptions, templateFields);
    }

    @Test
    void systemRoleWithMatchingKeysCannotUseProjectOperationsOrWriteAudit() {
        UserDTO user = new UserDTO();
        grant(user, UserRoleType.SYSTEM, UserRoleScope.SYSTEM, TEMPLATE_PERMISSIONS);
        bindUser(user, TARGET_PROJECT);
        LocalRealm realm = new LocalRealm();
        for (String permission : TEMPLATE_PERMISSIONS) {
            assertTrue(realm.isPermitted(null, permission));
        }

        assertThrows(UnauthorizedException.class, () -> service.list(TARGET_PROJECT, SCENE));
        assertThrows(UnauthorizedException.class, () -> service.getCustomFieldDTOWithCheck(FIELD_ID));
        assertThrows(UnauthorizedException.class, () -> service.add(draft(TARGET_PROJECT), null));
        assertThrows(UnauthorizedException.class, () -> service.update(draft(TARGET_PROJECT), null));
        assertThrows(UnauthorizedException.class, () -> service.delete(FIELD_ID));
        assertThrows(UnauthorizedException.class, () -> logs.addLog(auditRequest(TARGET_PROJECT)));
        assertThrows(UnauthorizedException.class, () -> logs.updateLog(auditRequest(TARGET_PROJECT)));
        assertThrows(UnauthorizedException.class, () -> logs.deleteLog(FIELD_ID));
        verify(fields, times(5)).selectByPrimaryKey(FIELD_ID);
        verifyNoMoreInteractions(fields);
        verifyNoInteractions(parameters, fieldOptions, templateFields);
    }

    @Test
    void targetReadPermissionDoesNotAllowWritesOrAuditReads() {
        bindUser(CURRENT_PROJECT, false, PROJECT_TEMPLATE_READ);
        assertEquals(TARGET_PROJECT, service.getCustomFieldDTOWithCheck(FIELD_ID).getScopeId());

        assertThrows(UnauthorizedException.class, () -> logs.addLog(auditRequest(TARGET_PROJECT)));
        assertThrows(UnauthorizedException.class, () -> logs.updateLog(auditRequest(TARGET_PROJECT)));
        assertThrows(UnauthorizedException.class, () -> logs.deleteLog(FIELD_ID));
        assertThrows(UnauthorizedException.class, () -> service.add(draft(TARGET_PROJECT), null));
        assertThrows(UnauthorizedException.class, () -> service.update(draft(TARGET_PROJECT), null));
        assertThrows(UnauthorizedException.class, () -> service.delete(FIELD_ID));
        verifyNoInteractions(parameters, templateFields);
    }

    @Test
    void readsAndWritesWithinTheCurrentProjectWithMatchingPermissions() {
        bindUser(TARGET_PROJECT, false, PROJECT_TEMPLATE_READ, PROJECT_TEMPLATE_UPDATE, PROJECT_TEMPLATE_DELETE);
        enableProjectTemplate();
        List<CustomFieldOption> expectedOptions = List.of(new CustomFieldOption());
        when(fieldOptions.getByFieldId(FIELD_ID)).thenReturn(expectedOptions);

        assertTrue(service.list(TARGET_PROJECT, SCENE).isEmpty());
        verify(fields).selectByExample(argThat(example -> example.getOredCriteria().getFirst().getAllCriteria().stream()
                .anyMatch(criterion -> "scope_id =".equals(criterion.getCondition()) && TARGET_PROJECT.equals(criterion.getValue()))));
        assertEquals(expectedOptions, service.getCustomFieldDTOWithCheck(FIELD_ID).getOptions());
        List<CustomFieldOptionRequest> options = List.of(new CustomFieldOptionRequest());
        service.update(draft(TARGET_PROJECT), options);
        service.delete(FIELD_ID);

        verify(fieldOptions).updateByFieldId(FIELD_ID, options);
        verify(fields).updateByPrimaryKeySelective(any(CustomField.class));
        verify(fields).deleteByPrimaryKey(FIELD_ID);
        verify(fieldOptions).deleteByFieldId(FIELD_ID);
        verify(templateFields).deleteByExample(any(TemplateCustomFieldExample.class));
    }

    @Test
    void usesTheStoredProjectAndSceneForAuthorizedUpdateAndAudit() {
        bindUser(CURRENT_PROJECT, false, PROJECT_TEMPLATE_UPDATE);
        enableProjectTemplate();
        CustomField update = draft(CURRENT_PROJECT);
        update.setScene(TemplateScene.BUG.name());
        when(fields.selectByExample(any(CustomFieldExample.class))).thenAnswer(invocation -> {
            CustomFieldExample example = invocation.getArgument(0);
            assertTrue(example.getOredCriteria().getFirst().getAllCriteria().stream()
                    .anyMatch(criterion -> "scope_id =".equals(criterion.getCondition()) && TARGET_PROJECT.equals(criterion.getValue())));
            return List.of();
        });

        service.update(update, null);
        verify(parameters).getOrgTemplateEnableKeyByScene(SCENE);
        assertNull(update.getScopeId());
        assertNull(update.getScopeType());
        assertNull(update.getScene());
        verify(fields).updateByPrimaryKeySelective(update);
        verifyNoInteractions(fieldOptions);

        assertEquals(TARGET_PROJECT, logs.updateLog(auditRequest(CURRENT_PROJECT)).getProjectId());
        assertThrows(UnauthorizedException.class, () -> logs.deleteLog(FIELD_ID));

        bindUser(CURRENT_PROJECT, false, PROJECT_TEMPLATE_DELETE);
        assertThrows(UnauthorizedException.class, () -> logs.updateLog(auditRequest(CURRENT_PROJECT)));
        assertEquals(TARGET_ORG, logs.deleteLog(FIELD_ID).getOrganizationId());
    }

    @Test
    void addsToAnAuthorizedProjectWithProjectScope() {
        bindUser(TARGET_PROJECT, false, PROJECT_TEMPLATE_ADD);
        enableProjectTemplate();
        ProjectCustomFieldService addService = spy(service);
        CustomField draft = draft(TARGET_PROJECT);
        doReturn(draft).when(addService).baseAdd(eq(draft), any());

        assertSame(draft, addService.add(draft, List.of(new CustomFieldOptionRequest())));
        assertEquals(TemplateScopeType.PROJECT.name(), draft.getScopeType());
        assertFalse(draft.getInternal());
        verify(addService).baseAdd(eq(draft), any());

        assertEquals(TARGET_PROJECT, logs.addLog(auditRequest(TARGET_PROJECT)).getProjectId());
    }

    @Test
    void preservesDefaultOrganizationTemplateAndInternalFieldRulesForAdmin() {
        bindUser(CURRENT_PROJECT, true);
        field.setInternal(true);
        field.setRefId("organization-field");
        String internalFieldKey = field.getName();
        assertTrue(service.list(TARGET_PROJECT, SCENE).isEmpty());
        assertEquals(internalFieldKey, service.getCustomFieldDTOWithCheck(FIELD_ID).getInternalFieldKey());
        assertEquals(PROJECT_TEMPLATE_PERMISSION, assertThrows(MSException.class, () -> service.update(draft(TARGET_PROJECT), null)).getErrorCode());
        assertEquals(PROJECT_TEMPLATE_PERMISSION, assertThrows(MSException.class, () -> service.add(draft(TARGET_PROJECT), null)).getErrorCode());
        assertEquals(INTERNAL_CUSTOM_FIELD_PERMISSION, assertThrows(MSException.class, () -> service.delete(FIELD_ID)).getErrorCode());

        enableProjectTemplate();
        CustomField update = draft(TARGET_PROJECT);
        service.update(update, null);
        assertNull(update.getName());
        verify(fields).updateByPrimaryKeySelective(update);
    }

    @Test
    void rejectsOrganizationFieldsBeforeProjectLookupEvenForAdmin() {
        bindUser(CURRENT_PROJECT, true);
        field.setScopeType(TemplateScopeType.ORGANIZATION.name());

        assertThrows(UnauthorizedException.class, () -> service.getCustomFieldDTOWithCheck(FIELD_ID));
        assertThrows(UnauthorizedException.class, () -> service.update(draft(TARGET_PROJECT), null));
        assertThrows(UnauthorizedException.class, () -> service.delete(FIELD_ID));
        verifyNoInteractions(projects, parameters, fieldOptions, templateFields);
    }

    @Test
    void preservesNotFoundForMissingFieldOrProject() {
        bindUser(CURRENT_PROJECT, true);
        assertEquals(NOT_FOUND, assertThrows(MSException.class, () -> service.getCustomFieldDTOWithCheck("missing")).getErrorCode());
        when(projects.selectByPrimaryKey(TARGET_PROJECT)).thenReturn(null);
        assertEquals(NOT_FOUND, assertThrows(MSException.class, () -> service.getCustomFieldDTOWithCheck(FIELD_ID)).getErrorCode());
        verifyNoInteractions(fieldOptions);
    }

    private void enableProjectTemplate() {
        when(parameters.getValue(TARGET_ORG, TEMPLATE_KEY)).thenReturn("false");
    }

    private CustomField draft(String projectId) {
        CustomField draft = new CustomField();
        draft.setId(FIELD_ID);
        draft.setName("更新字段");
        draft.setScopeId(projectId);
        draft.setScene(SCENE);
        return draft;
    }

    private CustomFieldUpdateRequest auditRequest(String projectId) {
        CustomFieldUpdateRequest request = new CustomFieldUpdateRequest();
        request.setId(FIELD_ID);
        request.setScopeId(projectId);
        request.setScene(SCENE);
        return request;
    }

    private void bindUser(String currentProject, boolean admin, String... targetPermissions) {
        UserDTO user = new UserDTO();
        if (admin) {
            UserRole role = new UserRole();
            role.setId(InternalUserRole.ADMIN.getValue());
            user.getUserRoles().add(role);
        } else {
            grant(user, UserRoleType.PROJECT, CURRENT_PROJECT, TEMPLATE_PERMISSIONS);
            grant(user, UserRoleType.PROJECT, TARGET_PROJECT, targetPermissions);
        }
        bindUser(user, currentProject);
    }

    private void bindUser(UserDTO user, String currentProject) {
        user.setId("user");
        user.setLastProjectId(currentProject);
        when(users.getUserDTO(user.getId())).thenReturn(user);
        SimpleSession session = new SimpleSession();
        session.setAttribute(SessionConstants.ATTR_USER, SessionUser.fromUser(user, "test-session"));
        Subject subject = mock(Subject.class);
        when(subject.getSession()).thenReturn(session);
        ThreadContext.bind(subject);
        SessionUtils.setCurrentProjectId(currentProject);
        SessionUtils.setCurrentOrganizationId("organization-a");
    }

    private void grant(UserDTO user, UserRoleType type, String sourceId, String... permissions) {
        UserRole role = new UserRole();
        role.setId(sourceId + "-role");
        role.setType(type.name());
        user.getUserRoles().add(role);

        UserRoleRelation relation = new UserRoleRelation();
        relation.setId(sourceId + "-relation");
        relation.setRoleId(role.getId());
        relation.setSourceId(sourceId);
        user.getUserRoleRelations().add(relation);

        UserRoleResourceDTO resource = new UserRoleResourceDTO();
        resource.setUserRole(role);
        resource.setUserRolePermissions(Arrays.stream(permissions).map(permissionId -> {
            UserRolePermission permission = new UserRolePermission();
            permission.setPermissionId(permissionId);
            return permission;
        }).toList());
        user.getUserRolePermissions().add(resource);
    }
}
