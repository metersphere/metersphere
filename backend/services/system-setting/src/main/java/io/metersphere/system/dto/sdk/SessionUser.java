package io.metersphere.system.dto.sdk;

import io.metersphere.system.dto.user.UserDTO;
import lombok.Getter;
import lombok.Setter;
import org.springframework.beans.BeanUtils;

import java.io.Serializable;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

@Setter
@Getter
public class SessionUser extends UserDTO implements Serializable {
    private static final long serialVersionUID = -7149638440406959033L;
    private static final SecureRandom CSRF_RANDOM = new SecureRandom();
    private static final String CSRF_PREFIX = "v3.";
    private static final Pattern CSRF_FORMAT = Pattern.compile(Pattern.quote(CSRF_PREFIX) + "[A-Za-z0-9_-]{43}");
    private String csrfToken;
    private String sessionId;

    private SessionUser() {
    }

    public static SessionUser fromUser(UserDTO user, String sessionId) {
        byte[] random = new byte[32];
        CSRF_RANDOM.nextBytes(random);
        String csrfToken = CSRF_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        return fromUser(user, sessionId, csrfToken);
    }

    public SessionUser refreshFrom(UserDTO user) {
        return fromUser(user, sessionId, csrfToken);
    }

    public boolean hasCurrentCsrfToken() {
        return csrfToken != null && CSRF_FORMAT.matcher(csrfToken).matches();
    }

    private static SessionUser fromUser(UserDTO user, String sessionId, String csrfToken) {
        SessionUser sessionUser = new SessionUser();
        BeanUtils.copyProperties(user, sessionUser);
        sessionUser.csrfToken = csrfToken;
        sessionUser.sessionId = sessionId;
        return sessionUser;
    }
}
