package io.metersphere.system.dto.sdk;

import io.metersphere.sdk.util.RsaKey;
import io.metersphere.sdk.util.RsaUtils;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoginRequest {
    private static final int MAX_ENCRYPTED_CREDENTIAL_LENGTH = 2048;
    private static final int MAX_CREDENTIAL_LENGTH = 256;

    @NotBlank(message = "{user_name_is_null}")
    @Size(max = MAX_ENCRYPTED_CREDENTIAL_LENGTH, message = "{user_name_length_too_long}")
    private String username;
    @NotBlank(message = "{password_is_null}")
    @Size(max = MAX_ENCRYPTED_CREDENTIAL_LENGTH, message = "{password_length_too_long}")
    private String password;
    private String authenticate;

    @Size(max = MAX_CREDENTIAL_LENGTH, message = "{user_name_length_too_long}")
    public String getUsername() {
        return decryptCredential(username);
    }

    @Size(max = MAX_CREDENTIAL_LENGTH, message = "{password_length_too_long}")
    public String getPassword() {
        return decryptCredential(password);
    }

    private static String decryptCredential(String credential) {
        if (credential == null || credential.length() > MAX_ENCRYPTED_CREDENTIAL_LENGTH) {
            return credential;
        }
        try {
            RsaKey rsaKey = RsaUtils.getRsaKey();
            return RsaUtils.privateDecrypt(credential, rsaKey.getPrivateKey());
        } catch (Exception e) {
            return credential;
        }
    }
}
