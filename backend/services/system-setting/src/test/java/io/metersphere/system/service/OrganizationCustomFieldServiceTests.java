package io.metersphere.system.service;

import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.TemplateScene;
import io.metersphere.sdk.constants.TemplateScopeType;
import io.metersphere.sdk.constants.UserRoleType;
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
import io.metersphere.system.dto.user.UserDTO;
import io.metersphere.system.dto.user.UserRoleResourceDTO;
import io.metersphere.system.mapper.CustomFieldMapper;
import io.metersphere.system.mapper.ExtOrganizationCustomFieldMapper;
import io.metersphere.system.mapper.TemplateCustomFieldMapper;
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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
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
    private final OrganizationCustomFieldService service = new OrganizationCustomFieldService();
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
        ReflectionTestUtils.setField(service, "baseOrganizationParameterService", mock(BaseOrganizationParameterService.class));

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
        OrganizationCustomFieldLogService logService = new OrganizationCustomFieldLogService();
        ReflectionTestUtils.setField(logService, "organizationCustomFieldService", service);

        assertEquals(TARGET_ORG, logService.deleteLog(FIELD_ID).getOrganizationId());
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
