package io.metersphere.system.service;

import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.TemplateScene;
import io.metersphere.sdk.constants.TemplateScopeType;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.config.PermissionCache;
import io.metersphere.system.config.PermissionConfig;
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
import io.metersphere.system.mapper.ExtOrganizationCustomFieldMapper;
import io.metersphere.system.mapper.TemplateCustomFieldMapper;
import io.metersphere.system.security.realm.LocalRealm;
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
import org.springframework.context.MessageSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.List;

import static io.metersphere.sdk.constants.PermissionConstants.ORGANIZATION_TEMPLATE_DELETE;
import static io.metersphere.sdk.constants.PermissionConstants.ORGANIZATION_TEMPLATE_READ;
import static io.metersphere.sdk.constants.PermissionConstants.ORGANIZATION_TEMPLATE_UPDATE;
import static io.metersphere.system.controller.handler.result.MsHttpResultCode.NOT_FOUND;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class OrganizationCustomFieldServiceTests {

    private static final String CURRENT_ORG = "organization-a";
    private static final String TARGET_ORG = "organization-b";
    private static final String FIELD_ID = "field";

    private final CustomFieldMapper fieldMapper = mock(CustomFieldMapper.class);
    private final BaseCustomFieldOptionService optionService = mock(BaseCustomFieldOptionService.class);
    private final TemplateCustomFieldMapper templateMapper = mock(TemplateCustomFieldMapper.class);
    private final ExtOrganizationCustomFieldMapper organizationFieldMapper = mock(ExtOrganizationCustomFieldMapper.class);
    private final BaseOrganizationParameterService parameters = mock(BaseOrganizationParameterService.class);
    private final OrganizationCustomFieldService service = new OrganizationCustomFieldService();
    private final OrganizationCustomFieldLogService logService = new OrganizationCustomFieldLogService();
    private final CustomField field = new CustomField();
    private MessageSource previousMessages;
    private MockedStatic<CommonBeanFactory> beans;

    @BeforeEach
    void setUp() throws Exception {
        previousMessages = (MessageSource) ReflectionTestUtils.getField(Translator.class, "messageSource");
        new Translator().setMessageSource(new StaticMessageSource());
        PermissionCache cache = new PermissionConfig().permissionCache();
        beans = mockStatic(CommonBeanFactory.class, CALLS_REAL_METHODS);
        beans.when(() -> CommonBeanFactory.getBean(PermissionCache.class)).thenReturn(cache);
        ReflectionTestUtils.setField(service, "customFieldMapper", fieldMapper);
        ReflectionTestUtils.setField(service, "baseCustomFieldOptionService", optionService);
        ReflectionTestUtils.setField(service, "templateCustomFieldMapper", templateMapper);
        ReflectionTestUtils.setField(service, "extOrganizationCustomFieldMapper", organizationFieldMapper);
        ReflectionTestUtils.setField(service, "baseOrganizationParameterService", parameters);
        ReflectionTestUtils.setField(logService, "organizationCustomFieldService", service);

        field.setId(FIELD_ID);
        field.setName("custom field");
        field.setScopeId(TARGET_ORG);
        field.setScopeType(TemplateScopeType.ORGANIZATION.name());
        field.setScene(TemplateScene.FUNCTIONAL.name());
        field.setInternal(false);
        when(fieldMapper.selectByPrimaryKey(FIELD_ID)).thenReturn(field);
    }

    @AfterEach
    void tearDown() {
        beans.close();
        SessionUtils.clearCurrentOrganizationId();
        SessionUtils.clearCurrentProjectId();
        ServiceUtils.clearResourceName();
        ThreadContext.unbindSubject();
        new Translator().setMessageSource(previousMessages);
    }

    @Test
    void rejectsDetailWithoutReadPermissionInTheTargetOrganization() {
        bindUser();

        assertThrows(UnauthorizedException.class, () -> service.getCustomFieldDTOWithCheck(FIELD_ID));

        verifyNoInteractions(optionService);
    }

    @Test
    void rejectsDeletionWithOnlyReadPermissionInTheTargetOrganization() {
        bindUser(ORGANIZATION_TEMPLATE_READ);

        assertThrows(UnauthorizedException.class, () -> service.delete(FIELD_ID));

        verify(fieldMapper).selectByPrimaryKey(FIELD_ID);
        verifyNoMoreInteractions(fieldMapper);
        verifyNoInteractions(optionService, templateMapper, organizationFieldMapper);
    }

    @Test
    void rejectsProjectFieldsAtOrganizationEndpoints() {
        field.setScopeType(TemplateScopeType.PROJECT.name());
        bindUser(ORGANIZATION_TEMPLATE_READ, ORGANIZATION_TEMPLATE_DELETE);

        assertThrows(UnauthorizedException.class, () -> service.getCustomFieldDTOWithCheck(FIELD_ID));
        assertThrows(UnauthorizedException.class, () -> service.delete(FIELD_ID));

        verifyNoInteractions(optionService, templateMapper, organizationFieldMapper);
    }

    @Test
    void readsAndDeletesFieldsWithTheTargetOrganizationPermissions() {
        bindUser(ORGANIZATION_TEMPLATE_READ, ORGANIZATION_TEMPLATE_DELETE);
        List<CustomFieldOption> options = List.of(new CustomFieldOption());
        when(optionService.getByFieldId(FIELD_ID)).thenReturn(options);

        try (var organizationService = mockStatic(OrganizationService.class)) {
            var detail = service.getCustomFieldDTOWithCheck(FIELD_ID);
            assertEquals(TARGET_ORG, detail.getScopeId());
            assertEquals(options, detail.getOptions());
            service.delete(FIELD_ID);
        }

        verify(fieldMapper).deleteByExample(any(CustomFieldExample.class));
        verify(fieldMapper).deleteByPrimaryKey(FIELD_ID);
        verify(optionService).deleteByFieldId(FIELD_ID);
        verify(templateMapper).deleteByExample(any(TemplateCustomFieldExample.class));
    }

    @Test
    void assignsDeletionAuditToTheFieldOrganization() {
        bindUser(ORGANIZATION_TEMPLATE_DELETE);

        assertEquals(TARGET_ORG, logService.deleteLog(FIELD_ID).getOrganizationId());
    }

    @Test
    void rejectsProjectFieldsBeforeOrganizationUpdateOrAudit() {
        bindUser(ORGANIZATION_TEMPLATE_UPDATE);
        field.setScopeType(TemplateScopeType.PROJECT.name());
        field.setScopeId("project-b");
        CustomField update = new CustomField();
        update.setId(FIELD_ID);
        CustomFieldUpdateRequest request = new CustomFieldUpdateRequest();
        request.setId(FIELD_ID);

        assertThrows(UnauthorizedException.class, () -> service.update(update, null));
        assertThrows(UnauthorizedException.class, () -> logService.updateLog(request));

        verifyNoInteractions(parameters, optionService, templateMapper, organizationFieldMapper);
        verify(fieldMapper, times(2)).selectByPrimaryKey(FIELD_ID);
        verifyNoMoreInteractions(fieldMapper);
    }

    @Test
    void updatesOrganizationFieldAndSynchronizesProjectCopy() {
        bindUser(ORGANIZATION_TEMPLATE_UPDATE);
        SessionUtils.setCurrentOrganizationId(TARGET_ORG);
        SessionUtils.setCurrentProjectId("project-b");
        assertTrue(new LocalRealm().isPermitted(null, ORGANIZATION_TEMPLATE_UPDATE));

        CustomField projectField = new CustomField();
        projectField.setId("project-field");
        projectField.setScopeType(TemplateScopeType.PROJECT.name());
        projectField.setScopeId("project-b");
        projectField.setRefId(FIELD_ID);
        when(fieldMapper.selectByPrimaryKey(projectField.getId())).thenReturn(projectField);
        when(fieldMapper.selectByExample(argThat(example -> example.getOredCriteria().getFirst().getAllCriteria().stream()
                .anyMatch(criterion -> "ref_id =".equals(criterion.getCondition()) && FIELD_ID.equals(criterion.getValue())))))
                .thenReturn(List.of(projectField));
        CustomField update = new CustomField();
        update.setId(FIELD_ID);
        update.setScopeId(TARGET_ORG);
        update.setName("更新后的字段");
        List<CustomFieldOptionRequest> options = List.of(new CustomFieldOptionRequest());

        CustomFieldUpdateRequest request = new CustomFieldUpdateRequest();
        request.setId(FIELD_ID);
        assertEquals(FIELD_ID, logService.updateLog(request).getSourceId());
        try (var organizationService = mockStatic(OrganizationService.class)) {
            service.update(update, options);
            organizationService.verify(() -> OrganizationService.checkResourceExist(TARGET_ORG));
        }

        verify(fieldMapper).updateByPrimaryKeySelective(argThat(copy -> projectField.getId().equals(copy.getId())
                && FIELD_ID.equals(copy.getRefId()) && update.getName().equals(copy.getName()) && copy.getScopeId() == null));
        verify(fieldMapper).updateByPrimaryKeySelective(update);
        assertNull(update.getScopeId());
        verify(optionService).updateByFieldId(projectField.getId(), options);
        verify(optionService).updateByFieldId(FIELD_ID, options);
    }

    @Test
    void preservesNotFoundForMissingOrganizationUpdateAndAuditField() {
        CustomField update = new CustomField();
        update.setId("missing");
        CustomFieldUpdateRequest request = new CustomFieldUpdateRequest();
        request.setId(update.getId());

        assertEquals(NOT_FOUND, assertThrows(MSException.class, () -> service.update(update, null)).getErrorCode());
        assertEquals(NOT_FOUND, assertThrows(MSException.class, () -> logService.updateLog(request)).getErrorCode());
    }

    private void bindUser(String... targetPermissions) {
        UserDTO user = new UserDTO();
        user.setId("user");
        user.setLastOrganizationId(CURRENT_ORG);
        grant(user, CURRENT_ORG, ORGANIZATION_TEMPLATE_READ, ORGANIZATION_TEMPLATE_DELETE);
        grant(user, TARGET_ORG, targetPermissions);
        SimpleSession session = new SimpleSession();
        session.setAttribute(SessionConstants.ATTR_USER, SessionUser.fromUser(user, "test-session"));
        Subject subject = mock(Subject.class);
        when(subject.getSession()).thenReturn(session);
        ThreadContext.bind(subject);
    }

    private void grant(UserDTO user, String organizationId, String... permissions) {
        UserRole role = new UserRole();
        role.setId(organizationId + "-role");
        role.setType(UserRoleType.ORGANIZATION.name());
        user.getUserRoles().add(role);

        UserRoleRelation relation = new UserRoleRelation();
        relation.setId(organizationId + "-relation");
        relation.setRoleId(role.getId());
        relation.setSourceId(organizationId);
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
