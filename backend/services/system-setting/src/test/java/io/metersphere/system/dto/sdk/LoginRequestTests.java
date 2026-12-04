package io.metersphere.system.dto.sdk;

import io.metersphere.sdk.util.RsaKey;
import io.metersphere.sdk.util.RsaUtils;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginRequestTests {

    private final RsaKey originalKey = (RsaKey) ReflectionTestUtils.getField(RsaUtils.class, "rsaKey");
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    @AfterEach
    void tearDown() {
        ReflectionTestUtils.setField(RsaUtils.class, "rsaKey", originalKey);
        validatorFactory.close();
    }

    @ParameterizedTest
    @CsvSource({"2048, 344", "4096, 684"})
    void acceptsEncryptedCredentials(int bits, int encodedLength) throws Exception {
        RsaKey key = RsaUtils.createKeys(bits);
        RsaUtils.setRsaKey(key);
        String username = "test@example.invalid";
        String password = "sample-password-123";
        String encryptedUsername = encrypt(username, key);
        assertEquals(encodedLength, encryptedUsername.length());

        LoginRequest request = new LoginRequest();
        request.setUsername(encryptedUsername);
        request.setPassword(encrypt(password, key));

        assertTrue(validatorFactory.getValidator().validate(request).isEmpty());
        assertEquals(username, request.getUsername());
        assertEquals(password, request.getPassword());
    }

    @Test
    void retainsThePlaintextLengthLimit() throws Exception {
        RsaKey key = RsaUtils.createKeys(2048);
        RsaUtils.setRsaKey(key);
        LoginRequest request = new LoginRequest();
        request.setUsername("a".repeat(256));
        request.setPassword(encrypt("b".repeat(256), key));
        assertTrue(validatorFactory.getValidator().validate(request).isEmpty());

        request.setUsername("a".repeat(257));
        request.setPassword(encrypt("b".repeat(257), key));
        Set<String> invalidFields = validatorFactory.getValidator().validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
        assertEquals(Set.of("username", "password"), invalidFields);
    }

    private String encrypt(String value, RsaKey key) throws NoSuchAlgorithmException {
        String urlSafeCiphertext = RsaUtils.publicEncrypt(value, key.getPublicKey());
        return Base64.getEncoder().encodeToString(Base64.getUrlDecoder().decode(urlSafeCiphertext));
    }
}
