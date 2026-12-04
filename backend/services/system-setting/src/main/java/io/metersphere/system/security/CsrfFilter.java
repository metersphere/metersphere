package io.metersphere.system.security;


import io.metersphere.sdk.constants.SessionConstants;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.system.dto.sdk.SessionUser;
import io.metersphere.system.utils.SessionUtils;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.shiro.SecurityUtils;
import org.apache.shiro.web.filter.authc.AnonymousFilter;
import org.apache.shiro.web.util.WebUtils;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class CsrfFilter extends AnonymousFilter {

    @Override
    protected boolean onPreHandle(ServletRequest request, ServletResponse response, Object mappedValue) {
        HttpServletRequest httpServletRequest = WebUtils.toHttp(request);
        HttpServletResponse httpServletResponse = (HttpServletResponse) response;

        if (!SecurityUtils.getSubject().isAuthenticated()) {
            httpServletResponse.setHeader(SessionConstants.AUTHENTICATION_STATUS, SessionConstants.AUTHENTICATION_INVALID);
            return true;
        }
        // 错误页面不需要 csrf
        if (WebUtils.toHttp(request).getRequestURI().equals("/error")) {
            return true;
        }
        // api 过来的请求不需要 csrf
        if (ApiKeyHandler.isApiKeyCall(WebUtils.toHttp(request))) {
            return true;
        }
        // websocket 不需要csrf
        String websocketKey = httpServletRequest.getHeader("Sec-WebSocket-Key");
        if (StringUtils.isNotBlank(websocketKey)) {
            return true;
        }

        SessionUser user = SessionUtils.getAuthenticatedUser();
        if (user == null || !user.hasCurrentCsrfToken()) {
            httpServletResponse.setHeader(SessionConstants.AUTHENTICATION_STATUS, SessionConstants.AUTHENTICATION_INVALID);
            httpServletResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        }

        String csrfToken = httpServletRequest.getHeader(SessionConstants.CSRF_TOKEN);
        if (csrfToken == null || !MessageDigest.isEqual(
                user.getCsrfToken().getBytes(StandardCharsets.UTF_8), csrfToken.getBytes(StandardCharsets.UTF_8))) {
            httpServletResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        // 校验 referer
        validateReferer(httpServletRequest);
        return true;
    }

    private void validateReferer(HttpServletRequest request) {
        Environment env = CommonBeanFactory.getBean(Environment.class);
        String domains = env.getProperty("referer.urls");
        if (StringUtils.isBlank(domains)) {
            // 没有配置不校验
            return;
        }

        String[] split = StringUtils.split(domains, ",");
        String referer = request.getHeader(HttpHeaders.REFERER);
        if (split != null) {
            if (!ArrayUtils.contains(split, referer)) {
                throw new RuntimeException("csrf error");
            }
        }
    }
}
