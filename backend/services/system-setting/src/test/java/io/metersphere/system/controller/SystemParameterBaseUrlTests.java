package io.metersphere.system.controller;

import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.UserRoleScope;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.domain.UserRole;
import io.metersphere.system.domain.UserRolePermission;
import io.metersphere.system.domain.UserRoleRelation;
import io.metersphere.system.dto.sdk.SessionUser;
import io.metersphere.system.dto.user.UserDTO;
import io.metersphere.system.dto.user.UserRoleResourceDTO;
import io.metersphere.system.service.PermissionCheckService;
import io.metersphere.system.service.SystemParameterService;
import io.metersphere.system.service.UserLoginService;
import org.apache.shiro.authz.UnauthorizedException;
import org.apache.shiro.session.mgt.SimpleSession;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static io.metersphere.sdk.constants.PermissionConstants.SYSTEM_PARAMETER_SETTING_BASE_READ_UPDATE;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SystemParameterBaseUrlTests {
    private static final String BASE_URL = "https://site.example.test";
    private static final String USER_ID = "user";

    private final SystemParameterController controller = new SystemParameterController();
    private final SystemParameterService parameters = mock(SystemParameterService.class);
    private final UserLoginService users = mock(UserLoginService.class);
    private final Subject subject = mock(Subject.class);
    private MessageSource previousMessages;

    @BeforeEach
    void setUp() {
        previousMessages = (MessageSource) ReflectionTestUtils.getField(Translator.class, "messageSource");
        new Translator().setMessageSource(new StaticMessageSource());
        PermissionCheckService permissions = new PermissionCheckService();
        ReflectionTestUtils.setField(permissions, "userLoginService", users);
        ReflectionTestUtils.setField(controller, "systemParameterService", parameters);
        ReflectionTestUtils.setField(controller, "permissionCheckService", permissions);
        ThreadContext.bind(subject);
    }

    @AfterEach
    void tearDown() {
        ThreadContext.unbindSubject();
        new Translator().setMessageSource(previousMessages);
    }

    @Test
    void rejectsSavingTheSiteUrlWithoutAnAuthenticatedSession() {
        assertThrows(UnauthorizedException.class, () -> controller.saveBaseurl(BASE_URL));
        verifyNoInteractions(users, parameters);
    }

    @Test
    void rejectsAnOrganizationRoleWithTheSamePermissionName() {
        bindUser(UserRoleType.ORGANIZATION, "organization");
        assertThrows(UnauthorizedException.class, () -> controller.saveBaseurl(BASE_URL));
        verifyNoInteractions(parameters);
    }

    @Test
    void savesTheSiteUrlWithTheSystemRolePermission() {
        bindUser(UserRoleType.SYSTEM, UserRoleScope.SYSTEM);
        controller.saveBaseurl(BASE_URL);
        verify(parameters).saveBaseUrl(BASE_URL);
    }

    private void bindUser(UserRoleType type, String sourceId) {
        UserRole role = new UserRole();
        role.setId("role");
        role.setType(type.name());
        UserRoleRelation relation = new UserRoleRelation();
        relation.setId("relation");
        relation.setRoleId(role.getId());
        relation.setSourceId(sourceId);
        UserRolePermission permission = new UserRolePermission();
        permission.setPermissionId(SYSTEM_PARAMETER_SETTING_BASE_READ_UPDATE);
        UserRoleResourceDTO resource = new UserRoleResourceDTO();
        resource.setUserRole(role);
        resource.setUserRolePermissions(List.of(permission));

        UserDTO user = new UserDTO();
        user.setId(USER_ID);
        user.getUserRoles().add(role);
        user.getUserRoleRelations().add(relation);
        user.getUserRolePermissions().add(resource);
        when(users.getUserDTO(USER_ID)).thenReturn(user);

        SimpleSession session = new SimpleSession();
        session.setAttribute(SessionConstants.ATTR_USER, SessionUser.fromUser(user, "session"));
        when(subject.isAuthenticated()).thenReturn(true);
        when(subject.getSession(false)).thenReturn(session);
    }
}
