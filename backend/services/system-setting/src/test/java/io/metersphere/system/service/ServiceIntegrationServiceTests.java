package io.metersphere.system.service;

import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.config.PermissionCache;
import io.metersphere.system.config.PermissionConfig;
import io.metersphere.system.domain.Plugin;
import io.metersphere.system.domain.ServiceIntegration;
import io.metersphere.system.domain.ServiceIntegrationExample;
import io.metersphere.system.domain.UserRole;
import io.metersphere.system.domain.UserRolePermission;
import io.metersphere.system.domain.UserRoleRelation;
import io.metersphere.system.dto.request.ServiceIntegrationUpdateRequest;
import io.metersphere.system.dto.sdk.SessionUser;
import io.metersphere.system.dto.user.UserDTO;
import io.metersphere.system.dto.user.UserRoleResourceDTO;
import io.metersphere.system.mapper.ServiceIntegrationMapper;
import org.apache.shiro.authz.UnauthorizedException;
import org.apache.shiro.session.mgt.SimpleSession;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.context.MessageSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static io.metersphere.sdk.constants.PermissionConstants.SYSTEM_SERVICE_INTEGRATION_DELETE;
import static io.metersphere.sdk.constants.PermissionConstants.SYSTEM_SERVICE_INTEGRATION_READ;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class ServiceIntegrationServiceTests {

    private static final String CURRENT_ORG = "organization-a";
    private static final String TARGET_ORG = "organization-b";
    private static final String INTEGRATION_ID = "integration";
    private static final String PLUGIN_ID = "plugin";

    private final ServiceIntegrationMapper mapper = mock(ServiceIntegrationMapper.class);
    private final BasePluginService pluginService = mock(BasePluginService.class);
    private final ServiceIntegrationService service = new ServiceIntegrationService();
    private MessageSource previousMessages;
    private MockedStatic<CommonBeanFactory> beans;

    @BeforeEach
    void setUp() throws Exception {
        previousMessages = (MessageSource) ReflectionTestUtils.getField(Translator.class, "messageSource");
        new Translator().setMessageSource(new StaticMessageSource());
        PermissionCache cache = new PermissionConfig().permissionCache();
        beans = mockStatic(CommonBeanFactory.class, CALLS_REAL_METHODS);
        beans.when(() -> CommonBeanFactory.getBean(PermissionCache.class)).thenReturn(cache);
        ReflectionTestUtils.setField(service, "serviceIntegrationMapper", mapper);
        ReflectionTestUtils.setField(service, "basePluginService", pluginService);

        ServiceIntegration integration = new ServiceIntegration();
        integration.setId(INTEGRATION_ID);
        integration.setPluginId(PLUGIN_ID);
        integration.setOrganizationId(TARGET_ORG);
        when(mapper.selectByPrimaryKey(INTEGRATION_ID)).thenReturn(integration);
    }

    @AfterEach
    void tearDown() {
        beans.close();
        ThreadContext.unbindSubject();
        new Translator().setMessageSource(previousMessages);
    }

    @Test
    void rejectsDeletingAnIntegrationInAReadOnlyOrganization() {
        bindUser(SYSTEM_SERVICE_INTEGRATION_READ);

        assertThrows(UnauthorizedException.class, () -> service.delete(INTEGRATION_ID));

        verify(mapper).selectByPrimaryKey(INTEGRATION_ID);
        verifyNoMoreInteractions(mapper);
        verifyNoInteractions(pluginService);
    }

    @Test
    void deletesAnIntegrationOnlyWithinItsAuthorizedOrganization() {
        bindUser(SYSTEM_SERVICE_INTEGRATION_DELETE);
        when(mapper.deleteByExample(any(ServiceIntegrationExample.class))).thenReturn(1);

        service.delete(INTEGRATION_ID);

        verify(pluginService).checkPluginEnableAndPermission(PLUGIN_ID, TARGET_ORG);
        ArgumentCaptor<ServiceIntegrationExample> example = ArgumentCaptor.forClass(ServiceIntegrationExample.class);
        verify(mapper).deleteByExample(example.capture());
        var criteria = example.getValue().getOredCriteria();
        assertEquals(1, criteria.size());
        assertEquals(Map.of("id =", INTEGRATION_ID, "organization_id =", TARGET_ORG),
                criteria.getFirst().getAllCriteria().stream().collect(Collectors.toMap(
                        ServiceIntegrationExample.Criterion::getCondition, ServiceIntegrationExample.Criterion::getValue)));
    }

    @Test
    void rejectsWhenTheAuthorizedRecordNoLongerMatchesAtDeletion() {
        bindUser(SYSTEM_SERVICE_INTEGRATION_DELETE);
        when(mapper.deleteByExample(any(ServiceIntegrationExample.class))).thenReturn(0);

        assertThrows(UnauthorizedException.class, () -> service.delete(INTEGRATION_ID));
    }

    @Test
    void assignsTheDeleteLogToTheIntegrationOrganization() {
        bindUser(SYSTEM_SERVICE_INTEGRATION_DELETE);
        when(pluginService.get(PLUGIN_ID)).thenReturn(new Plugin());
        ServiceIntegrationLogService logService = new ServiceIntegrationLogService();
        ReflectionTestUtils.setField(logService, "serviceIntegrationService", service);
        ReflectionTestUtils.setField(logService, "basePluginService", pluginService);

        assertEquals(TARGET_ORG, logService.deleteLog(INTEGRATION_ID).getOrganizationId());
    }

    @Test
    void omitsOrganizationWhenUpdatingAnIntegration() {
        ServiceIntegrationUpdateRequest request = new ServiceIntegrationUpdateRequest();
        request.setId(INTEGRATION_ID);
        request.setOrganizationId(CURRENT_ORG);
        request.setEnable(true);

        when(mapper.updateByPrimaryKeySelective(any(ServiceIntegration.class))).thenAnswer(invocation -> {
            ServiceIntegration update = invocation.getArgument(0);
            assertEquals(INTEGRATION_ID, update.getId());
            assertEquals(Boolean.TRUE, update.getEnable());
            assertNull(update.getOrganizationId());
            return 1;
        });

        ServiceIntegration updated = service.update(request);

        verify(mapper).updateByPrimaryKeySelective(any(ServiceIntegration.class));
        assertEquals(TARGET_ORG, updated.getOrganizationId());
    }

    private void bindUser(String targetPermission) {
        UserDTO user = new UserDTO();
        user.setId("user");
        user.setLastOrganizationId(CURRENT_ORG);
        grant(user, CURRENT_ORG, SYSTEM_SERVICE_INTEGRATION_DELETE);
        grant(user, TARGET_ORG, targetPermission);

        SimpleSession session = new SimpleSession();
        session.setAttribute(SessionConstants.ATTR_USER, SessionUser.fromUser(user, "test-session"));
        Subject subject = mock(Subject.class);
        when(subject.getSession()).thenReturn(session);
        ThreadContext.bind(subject);
    }

    private void grant(UserDTO user, String organizationId, String permissionId) {
        UserRole role = new UserRole();
        role.setId(organizationId + "-role");
        role.setType(UserRoleType.ORGANIZATION.name());
        user.getUserRoles().add(role);

        UserRoleRelation relation = new UserRoleRelation();
        relation.setId(organizationId + "-relation");
        relation.setRoleId(role.getId());
        relation.setSourceId(organizationId);
        user.getUserRoleRelations().add(relation);

        UserRolePermission permission = new UserRolePermission();
        permission.setPermissionId(permissionId);
        UserRoleResourceDTO resource = new UserRoleResourceDTO();
        resource.setUserRole(role);
        resource.setUserRolePermissions(List.of(permission));
        user.getUserRolePermissions().add(resource);
    }
}
