package io.metersphere.system.security;

import io.metersphere.sdk.util.CodingUtils;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.system.domain.UserKey;
import io.metersphere.system.service.UserKeyService;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.BooleanUtils;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public class ApiKeyHandler {

    public static final String API_ACCESS_KEY = "accessKey";

    public static final String API_SIGNATURE = "signature";

    /**
     * 统一的鉴权失败提示：不区分 accessKey 是否存在、是否禁用、是否过期、签名是否合法，
     * 避免响应中泄露密钥相关信息，也避免被用于探测密钥状态。
     */
    private static final String AUTH_FAILED_MESSAGE = "Authentication failed";

    public static String getUser(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        return getUser(request.getHeader(API_ACCESS_KEY), request.getHeader(API_SIGNATURE));
    }

    public static Boolean isApiKeyCall(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        return !StringUtils.isBlank(request.getHeader(API_ACCESS_KEY)) && !StringUtils.isBlank(request.getHeader(API_SIGNATURE));
    }

    public static String getUser(String accessKey, String signature) {
        if (StringUtils.isBlank(accessKey) || StringUtils.isBlank(signature)) {
            return null;
        }
        UserKey userKey = CommonBeanFactory.getBean(UserKeyService.class).getUserKey(accessKey);
        if (userKey == null) {
            throw new RuntimeException(AUTH_FAILED_MESSAGE);
        }
        if (BooleanUtils.isFalse(userKey.getEnable())) {
            throw new RuntimeException(AUTH_FAILED_MESSAGE);
        }
        if (BooleanUtils.isFalse(userKey.getForever())) {
            if (userKey.getExpireTime() == null || userKey.getExpireTime() < System.currentTimeMillis()) {
                throw new RuntimeException(AUTH_FAILED_MESSAGE);
            }
        }
        String signatureDecrypt;
        try {
            // 严格解密：非 AES 密文的签名（例如伪造的明文 accessKey|timestamp）会直接解密失败，避免绕过校验
            signatureDecrypt = CodingUtils.aesDecryptStrict(signature, userKey.getSecretKey(), accessKey);
        } catch (Throwable t) {
            throw new RuntimeException(AUTH_FAILED_MESSAGE);
        }
        String[] signatureArray = StringUtils.split(StringUtils.trimToNull(signatureDecrypt), "|");
        if (signatureArray == null || signatureArray.length < 2) {
            throw new RuntimeException(AUTH_FAILED_MESSAGE);
        }
        if (!MessageDigest.isEqual(accessKey.getBytes(StandardCharsets.UTF_8), signatureArray[0].getBytes(StandardCharsets.UTF_8))) {
            throw new RuntimeException(AUTH_FAILED_MESSAGE);
        }
        long signatureTime;
        try {
            signatureTime = Long.parseLong(signatureArray[signatureArray.length - 1]);
        } catch (Exception e) {
            throw new RuntimeException(AUTH_FAILED_MESSAGE);
        }
        if (Math.abs(System.currentTimeMillis() - signatureTime) > 1800000) {
            //签名30分钟超时
            throw new RuntimeException(AUTH_FAILED_MESSAGE);
        }
        return userKey.getCreateUser();
    }
}
