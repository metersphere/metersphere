package io.metersphere.system.security.realm;


import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.constants.UserSource;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.dto.sdk.SessionUser;
import io.metersphere.system.dto.user.UserDTO;
import io.metersphere.system.service.UserLoginService;
import io.metersphere.system.utils.SessionUtils;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.authc.*;
import org.apache.shiro.authz.AuthorizationInfo;
import org.apache.shiro.realm.AuthorizingRealm;
import org.apache.shiro.session.Session;
import org.apache.shiro.subject.PrincipalCollection;
import org.apache.shiro.subject.SimplePrincipalCollection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


/**
 * 自定义Realm 注入service 可能会导致在 service的aop 失效，例如@Transactional,
 * 解决方法：
 * <p>
 * 1. 这里改成注入mapper，这样mapper 中的事务失效<br/>
 * 2. 这里仍然注入service，在配置ShiroConfig 的时候不去set realm, 等到spring 初始化完成之后
 * set realm
 * </p>
 */
public class LocalRealm extends AuthorizingRealm {

    private Logger logger = LoggerFactory.getLogger(LocalRealm.class);
    @Resource
    private UserLoginService userLoginService;

    @Override
    public String getName() {
        return "LOCAL";
    }

    /**
     * 角色认证
     */
    @Override
    protected AuthorizationInfo doGetAuthorizationInfo(PrincipalCollection principals) {
        return null;
    }

    /**
     * 登录认证
     */
    @Override
    protected AuthenticationInfo doGetAuthenticationInfo(AuthenticationToken authenticationToken) throws AuthenticationException {
        UsernamePasswordToken token = (UsernamePasswordToken) authenticationToken;
        Session session = SecurityUtils.getSubject().getSession();
        String login = (String) session.getAttribute("authenticate");

        String userId = token.getUsername();
        String password = String.valueOf(token.getPassword());

        if (StringUtils.equals(login, UserSource.LOCAL.name())) {
            return loginLocalMode(userId, password, session);
        }

        UserDTO user = getUserWithOutAuthenticate(userId);
        userId = user.getId();
        SessionUser sessionUser = getOrCreateSessionUser(user, session);
        session.setAttribute(SessionConstants.ATTR_USER, sessionUser);
        return createAuthenticationInfo(userId, password);

    }

    @Override
    public boolean isPermitted(PrincipalCollection principals, String permission) {
        return SessionUtils.hasPermission(SessionUtils.getCurrentOrganizationId(), SessionUtils.getCurrentProjectId(), permission);
    }

    private UserDTO getUserWithOutAuthenticate(String userId) {
        UserDTO user = userLoginService.getUserDTO(userId);
        String msg;
        if (user == null) {
            user = userLoginService.getUserDTOByEmail(userId);
            if (user == null) {
                msg = "The user does not exist: " + userId;
                logger.warn(msg);
                throw new UnknownAccountException(Translator.get("password_is_incorrect"));
            }
        }
        return user;
    }

    private AuthenticationInfo loginLocalMode(String userId, String password, Session session) {
        UserDTO user = userLoginService.getUserDTO(userId);
        String msg;
        if (user == null) {
            user = userLoginService.getUserDTOByEmail(userId);
            if (user == null) {
                msg = "The user does not exist: " + userId;
                logger.warn(msg);
                throw new UnknownAccountException(Translator.get("password_is_incorrect"));
            }
            userId = user.getId();
        }
        // 密码验证
        if (!userLoginService.checkUserPassword(userId, password)) {
            throw new IncorrectCredentialsException(Translator.get("password_is_incorrect"));
        }
        SessionUser sessionUser = getOrCreateSessionUser(user, session);
        SessionUtils.putUser(sessionUser);
        return createAuthenticationInfo(userId, password);
    }

    private AuthenticationInfo createAuthenticationInfo(String userId, String password) {
        SimpleAuthenticationInfo info = new SimpleAuthenticationInfo(userId, password, getName());
        // Keep sessions readable by Shiro 2 nodes during rolling upgrades and rollbacks.
        info.setPrincipals(new SimplePrincipalCollection(userId, getName()));
        return info;
    }

    private SessionUser getOrCreateSessionUser(UserDTO user, Session session) {
        String sessionId = (String) session.getId();
        if (session.getAttribute(SessionConstants.ATTR_USER) instanceof SessionUser currentUser
                && currentUser.hasCurrentCsrfToken()
                && StringUtils.equals(currentUser.getId(), user.getId())
                && StringUtils.equals(currentUser.getSessionId(), sessionId)) {
            return currentUser.refreshFrom(user);
        }
        return SessionUser.fromUser(user, sessionId);
    }
}
