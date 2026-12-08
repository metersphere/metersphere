package io.metersphere.system.service;

import io.metersphere.sdk.constants.InternalUserRole;
import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.UserRoleScope;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.system.config.PermissionCache;
import io.metersphere.system.config.PermissionConfig;
import io.metersphere.system.domain.UserRole;
import io.metersphere.system.domain.UserRolePermission;
import io.metersphere.system.domain.UserRoleRelation;
import io.metersphere.system.dto.sdk.SessionUser;
import io.metersphere.system.dto.user.UserDTO;
import io.metersphere.system.dto.user.UserRoleResourceDTO;
import io.metersphere.system.security.realm.LocalRealm;
import io.metersphere.system.utils.SessionUtils;
import org.apache.shiro.session.mgt.SimpleSession;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;

import static io.metersphere.sdk.constants.PermissionConstants.*;
import static io.metersphere.system.service.BaseUserRolePermissionServiceTests.ORGANIZATION_EXTENSION;
import static io.metersphere.system.service.BaseUserRolePermissionServiceTests.registerPermission;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class RolePermissionScopeTests {
    private static final String USER = "sample-user";
    private static final String ORGANIZATION = "sample-organization";
    private static final String PROJECT = "sample-project";

    private final UserDTO user = new UserDTO();
    private final PermissionCheckService service = new PermissionCheckService();
    private MockedStatic<CommonBeanFactory> beans;

    @BeforeEach
    void setUp() throws Exception {
        PermissionCache cache = new PermissionConfig().permissionCache();
        registerPermission(cache, UserRoleType.ORGANIZATION, ORGANIZATION_EXTENSION);
        beans = mockStatic(CommonBeanFactory.class, CALLS_REAL_METHODS);
        beans.when(() -> CommonBeanFactory.getBean(PermissionCache.class)).thenReturn(cache);

        UserLoginService login = mock(UserLoginService.class);
        when(login.getUserDTO(USER)).thenReturn(user);
        ReflectionTestUtils.setField(service, "userLoginService", login);
        user.setId(USER);
    }

    @AfterEach
    void tearDown() {
        SessionUtils.clearCurrentOrganizationId();
        SessionUtils.clearCurrentProjectId();
        ThreadContext.unbindSubject();
        if (beans != null) {
            beans.close();
        }
    }

    @Test
    void sessionAndExplicitSourceShareTheOrganizationPermissionProjection() {
        addRole("organization-role", UserRoleType.ORGANIZATION, ORGANIZATION, ORGANIZATION,
                SYSTEM_SERVICE_INTEGRATION_READ, SYSTEM_USER_READ, PROJECT_BASE_INFO_READ, ORGANIZATION_EXTENSION);
        bindSession();
        LocalRealm realm = new LocalRealm();

        assertFalse(realm.isPermitted(null, SYSTEM_USER_READ));
        assertFalse(SessionUtils.hasPermission(ORGANIZATION, PROJECT, PROJECT_BASE_INFO_READ));
        assertTrue(realm.isPermitted(null, SYSTEM_SERVICE_INTEGRATION_READ));
        assertTrue(realm.isPermitted(null, ORGANIZATION_EXTENSION));
        assertFalse(SessionUtils.hasPermission("other-organization", PROJECT, SYSTEM_SERVICE_INTEGRATION_READ));
        assertFalse(SessionUtils.hasPermission("other-organization", PROJECT, ORGANIZATION_EXTENSION));
        assertFalse(service.userHasSourcePermission(USER, ORGANIZATION, SYSTEM_USER_READ, UserRoleType.ORGANIZATION.name()));
        assertTrue(service.userHasSourcePermission(USER, ORGANIZATION, SYSTEM_SERVICE_INTEGRATION_READ, UserRoleType.ORGANIZATION.name()));
        assertTrue(service.userHasSourcePermission(USER, ORGANIZATION, ORGANIZATION_EXTENSION, UserRoleType.ORGANIZATION.name()));
        assertFalse(service.userHasSourcePermission(USER, "other-organization", SYSTEM_SERVICE_INTEGRATION_READ, UserRoleType.ORGANIZATION.name()));
        assertFalse(service.userHasSourcePermission(USER, "other-organization", ORGANIZATION_EXTENSION, UserRoleType.ORGANIZATION.name()));
    }

    @Test
    void keepsBothLegacyTaskCenterGrantsForTheAssignedOrganization() {
        addRole(InternalUserRole.ORG_ADMIN.getValue(), UserRoleType.ORGANIZATION, UserRoleScope.GLOBAL, ORGANIZATION,
                ORGANIZATION_TASK_CENTER_READ, ORGANIZATION_TASK_CENTER_READ_STOP);
        bindSession();

        assertTrue(SessionUtils.hasPermission(ORGANIZATION, PROJECT, ORGANIZATION_TASK_CENTER_READ));
        assertTrue(SessionUtils.hasPermission(ORGANIZATION, PROJECT, ORGANIZATION_TASK_CENTER_READ_STOP));
        assertFalse(SessionUtils.hasPermission("other-organization", PROJECT, ORGANIZATION_TASK_CENTER_READ));
        assertTrue(service.userHasSourcePermission(USER, ORGANIZATION, ORGANIZATION_TASK_CENTER_READ, UserRoleType.ORGANIZATION.name()));
        assertTrue(service.userHasSourcePermission(USER, ORGANIZATION, ORGANIZATION_TASK_CENTER_READ_STOP, UserRoleType.ORGANIZATION.name()));
        assertFalse(service.userHasSourcePermission(USER, "other-organization", ORGANIZATION_TASK_CENTER_READ_STOP, UserRoleType.ORGANIZATION.name()));
    }

    @Test
    void stillEvaluatesSystemAndProjectGrantsWithTheirOriginalSources() {
        String systemGrant = "FIXTURE_SYSTEM:READ";
        String projectGrant = "FIXTURE_PROJECT:READ";
        addRole(InternalUserRole.MEMBER.getValue(), UserRoleType.SYSTEM, UserRoleScope.GLOBAL, UserRoleScope.SYSTEM, systemGrant);
        addRole(InternalUserRole.PROJECT_MEMBER.getValue(), UserRoleType.PROJECT, UserRoleScope.GLOBAL, PROJECT, projectGrant);
        bindSession();

        assertTrue(SessionUtils.hasPermission(ORGANIZATION, PROJECT, systemGrant));
        assertTrue(SessionUtils.hasPermission(ORGANIZATION, PROJECT, projectGrant));
        assertFalse(SessionUtils.hasPermission(ORGANIZATION, "other-project", projectGrant));
        assertTrue(service.userHasSourcePermission(USER, UserRoleScope.SYSTEM, systemGrant, UserRoleType.SYSTEM.name()));
        assertTrue(service.userHasSourcePermission(USER, PROJECT, projectGrant, UserRoleType.PROJECT.name()));
        assertFalse(service.userHasSourcePermission(USER, PROJECT, systemGrant, UserRoleType.SYSTEM.name()));
    }

    @Test
    void aggregatesOnlyRequestedPermissionsFromRequestedProjects() {
        String sharedProjectGrant = "FIXTURE_PROJECT:READ";
        String secondProject = "sample-project-two";
        addRole("project-role", UserRoleType.PROJECT, PROJECT, PROJECT, sharedProjectGrant, "FIXTURE_PROJECT:READ+UPDATE");
        addRole("global-project-role", UserRoleType.PROJECT, UserRoleScope.GLOBAL, secondProject, sharedProjectGrant, PROJECT_BASE_INFO_READ);
        addRole("outside-project-role", UserRoleType.PROJECT, "outside-project", "outside-project", sharedProjectGrant);
        addRole("organization-role", UserRoleType.ORGANIZATION, ORGANIZATION, ORGANIZATION, ORGANIZATION_EXTENSION);

        Map<String, Set<String>> result = service.getHasUserPermissionProjectIds(USER,
                Set.of(PROJECT, secondProject, "empty-project", ORGANIZATION),
                Set.of(sharedProjectGrant, PROJECT_BASE_INFO_READ, ORGANIZATION_EXTENSION));

        assertEquals(Map.of(sharedProjectGrant, Set.of(PROJECT, secondProject), PROJECT_BASE_INFO_READ, Set.of(secondProject)), result);
    }

    @Test
    void keepsTheSuperAdminBypass() {
        addRole(InternalUserRole.ADMIN.getValue(), UserRoleType.SYSTEM, UserRoleScope.GLOBAL, UserRoleScope.SYSTEM);
        bindSession();

        assertTrue(SessionUtils.hasPermission(ORGANIZATION, PROJECT, "FIXTURE:READ"));
        assertTrue(service.userHasSourcePermission(USER, PROJECT, "FIXTURE:READ", UserRoleType.PROJECT.name()));
    }

    private void bindSession() {
        SimpleSession session = new SimpleSession();
        session.setAttribute(SessionConstants.ATTR_USER, SessionUser.fromUser(user, "sample-session"));
        Subject subject = mock(Subject.class);
        when(subject.getSession()).thenReturn(session);
        ThreadContext.bind(subject);
        SessionUtils.setCurrentOrganizationId(ORGANIZATION);
        SessionUtils.setCurrentProjectId(PROJECT);
    }

    private void addRole(String id, UserRoleType type, String scopeId, String sourceId, String... permissionIds) {
        UserRole role = new UserRole();
        role.setId(id);
        role.setType(type.name());
        role.setScopeId(scopeId);
        user.getUserRoles().add(role);

        UserRoleRelation relation = new UserRoleRelation();
        relation.setId(id + "-relation");
        relation.setRoleId(id);
        relation.setSourceId(sourceId);
        user.getUserRoleRelations().add(relation);

        UserRoleResourceDTO resource = new UserRoleResourceDTO();
        resource.setUserRole(role);
        resource.setUserRolePermissions(Arrays.stream(permissionIds).map(permissionId -> {
            UserRolePermission permission = new UserRolePermission();
            permission.setPermissionId(permissionId);
            return permission;
        }).toList());
        user.getUserRolePermissions().add(resource);
    }
}
