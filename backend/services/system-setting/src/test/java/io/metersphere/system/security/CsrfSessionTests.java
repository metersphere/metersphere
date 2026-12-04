package io.metersphere.system.security;

import io.metersphere.project.mapper.ProjectMapper;
import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.UserSource;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.system.controller.LoginController;
import io.metersphere.system.dto.sdk.LoginRequest;
import io.metersphere.system.dto.sdk.SessionUser;
import io.metersphere.system.dto.user.UserDTO;
import io.metersphere.system.security.realm.LocalRealm;
import io.metersphere.system.service.UserLoginService;
import io.metersphere.system.utils.SessionUtils;
import org.apache.shiro.authc.UsernamePasswordToken;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.session.mgt.SimpleSession;
import org.apache.shiro.subject.SimplePrincipalCollection;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.util.ThreadContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CsrfSessionTests {

    private static final String REFERER = "https://metersphere.example/";

    private final CsrfFilter filter = new CsrfFilter();

    @AfterEach
    void clearSubject() {
        ThreadContext.unbindSubject();
    }

    @Test
    void rejectsMissingTokenAndTokenFromAnotherSessionOfTheSameUser() {
        SessionUser current = signedInUser("session-one");
        SessionUser other = signedInUser("session-two");
        assertTrue(current.hasCurrentCsrfToken());
        assertNotEquals(current.getCsrfToken(), other.getCsrfToken());
        bindSubject(current);

        MockHttpServletResponse missing = new MockHttpServletResponse();
        assertFalse(filter.onPreHandle(request(null, REFERER), missing, null));
        assertEquals(403, missing.getStatus());

        MockHttpServletResponse mismatch = new MockHttpServletResponse();
        assertFalse(filter.onPreHandle(request(other.getCsrfToken(), REFERER), mismatch, null));
        assertEquals(403, mismatch.getStatus());
    }

    @Test
    void acceptsCurrentSessionTokenWithAllowedReferer() {
        SessionUser current = signedInUser("session-one");
        bindSubject(current);
        ApplicationContext previousContext = (ApplicationContext) ReflectionTestUtils.getField(CommonBeanFactory.class, "context");
        try (StaticApplicationContext context = new StaticApplicationContext()) {
            context.setEnvironment(new MockEnvironment().withProperty("referer.urls", REFERER));
            context.refresh();
            new CommonBeanFactory().setApplicationContext(context);

            assertTrue(filter.onPreHandle(request(current.getCsrfToken(), REFERER), new MockHttpServletResponse(), null));
            assertThrows(RuntimeException.class, () -> filter.onPreHandle(
                    request(current.getCsrfToken(), "https://other.example/"), new MockHttpServletResponse(), null));
        } finally {
            ReflectionTestUtils.setField(CommonBeanFactory.class, "context", previousContext);
        }
    }

    @Test
    void rejectsLegacySessionAtFilterAndLoginStateEndpoint() throws Exception {
        SessionUser legacy = signedInUser("legacy-session");
        legacy.setCsrfToken("legacy-token");
        bindSubject(legacy);

        MockHttpServletResponse filtered = new MockHttpServletResponse();
        assertFalse(filter.onPreHandle(request(legacy.getCsrfToken(), REFERER), filtered, null));
        assertEquals(401, filtered.getStatus());

        bindSubject(legacy);
        MockHttpServletResponse loginState = new MockHttpServletResponse();
        new LoginController().isLogin(loginState);
        assertEquals(401, loginState.getStatus());
    }

    @Test
    void refreshesLoginStateWithoutRotatingToken() throws Exception {
        SessionUser current = signedInUser("session-one");
        bindSubject(current);
        UserDTO updatedProfile = new UserDTO();
        updatedProfile.setId(current.getId());
        updatedProfile.setName("updated-user");
        updatedProfile.setLanguage("zh-CN");

        UserLoginService loginService = mock(UserLoginService.class);
        when(loginService.getUserDTO(current.getId())).thenReturn(updatedProfile);
        LoginController controller = new LoginController();
        ReflectionTestUtils.setField(controller, "userLoginService", loginService);
        ReflectionTestUtils.setField(controller, "projectMapper", mock(ProjectMapper.class));

        MockHttpServletResponse response = new MockHttpServletResponse();
        SessionUser refreshed = (SessionUser) controller.isLogin(response).getData();
        assertEquals(200, response.getStatus());
        assertEquals(updatedProfile.getName(), refreshed.getName());
        assertEquals(current.getSessionId(), refreshed.getSessionId());
        assertEquals(current.getCsrfToken(), refreshed.getCsrfToken());
    }

    @Test
    void reauthenticatingTheSameSessionKeepsItsToken() {
        SessionUser current = signedInUser("session-one");
        Subject subject = bindSubject(current);
        subject.getSession().setAttribute("authenticate", UserSource.LOCAL.name());
        UserDTO profile = new UserDTO();
        profile.setId(current.getId());
        String password = "test-password";
        UserLoginService loginService = mock(UserLoginService.class);
        when(loginService.getUserDTO(current.getId())).thenReturn(profile);
        when(loginService.checkUserPassword(current.getId(), password)).thenReturn(true);
        LocalRealm realm = new LocalRealm();
        ReflectionTestUtils.setField(realm, "userLoginService", loginService);

        realm.getAuthenticationInfo(new UsernamePasswordToken(current.getId(), password));

        assertEquals(current.getCsrfToken(), SessionUtils.getUser().getCsrfToken());
    }

    @Test
    void signingInUsesTheSessionIdAfterShiroAuthentication() {
        SessionUser current = signedInUser("session-one");
        SimpleSession session = new SimpleSession();
        session.setId(current.getSessionId());
        session.setAttribute(SessionConstants.ATTR_USER, current);
        Subject subject = mock(Subject.class);
        when(subject.getSession()).thenReturn(session);
        when(subject.isAuthenticated()).thenReturn(true);
        ThreadContext.bind(subject);

        LoginRequest request = mock(LoginRequest.class);
        when(request.getUsername()).thenReturn(current.getId());
        UserLoginService loginService = mock(UserLoginService.class);
        when(loginService.login(request)).thenCallRealMethod();

        SessionUser unchanged = (SessionUser) loginService.login(request).getData();
        assertEquals(current.getCsrfToken(), unchanged.getCsrfToken());

        doAnswer(invocation -> {
            session.setId("session-two");
            return null;
        }).when(subject).login(any(UsernamePasswordToken.class));

        SessionUser rotated = (SessionUser) loginService.login(request).getData();
        assertEquals("session-two", rotated.getSessionId());
        assertNotEquals(current.getCsrfToken(), rotated.getCsrfToken());
        assertSame(rotated, session.getAttribute(SessionConstants.ATTR_USER));
    }

    private SessionUser signedInUser(String sessionId) {
        UserDTO user = new UserDTO();
        user.setId("csrf-test-user");
        return SessionUser.fromUser(user, sessionId);
    }

    private Subject bindSubject(SessionUser user) {
        SimpleSession session = new SimpleSession();
        session.setId(user.getSessionId());
        session.setAttribute(SessionConstants.ATTR_USER, user);
        Subject subject = new Subject.Builder(new DefaultSecurityManager())
                .principals(new SimplePrincipalCollection(user.getId(), "test"))
                .session(session)
                .authenticated(true)
                .buildSubject();
        ThreadContext.bind(subject);
        return subject;
    }

    private MockHttpServletRequest request(String token, String referer) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/csrf-test");
        if (token != null) {
            request.addHeader(SessionConstants.CSRF_TOKEN, token);
        }
        request.addHeader(HttpHeaders.REFERER, referer);
        return request;
    }
}
