package io.metersphere.system.config;

import io.metersphere.sdk.file.FileRequest;
import io.metersphere.sdk.file.MinioRepository;
import io.metersphere.sdk.util.RsaKey;
import io.metersphere.sdk.util.RsaUtils;
import io.minio.MinioClient;
import io.minio.errors.ErrorResponseException;
import io.minio.messages.ErrorResponse;
import org.apache.commons.lang3.SerializationUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RsaConfigTests {

    private final MinioRepository repository = mock(MinioRepository.class);
    private final RedissonClient redisson = mock(RedissonClient.class);
    private final RLock lock = mock(RLock.class);
    private final RsaConfig config = new RsaConfig(mock(MinioClient.class), repository, redisson);
    private Object previousKey;

    @BeforeEach
    void setUp() throws InterruptedException {
        previousKey = ReflectionTestUtils.getField(RsaUtils.class, "rsaKey");
        when(redisson.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(30, TimeUnit.SECONDS)).thenReturn(true);
    }

    @AfterEach
    void restoreKey() {
        ReflectionTestUtils.setField(RsaUtils.class, "rsaKey", previousKey);
    }

    @Test
    void replacesAStoredWeakKeyUnderTheSharedLock() throws Exception {
        RsaKey weakKey = RsaUtils.createKeys(1024);
        store(weakKey);

        config.init();

        ArgumentCaptor<byte[]> saved = ArgumentCaptor.forClass(byte[].class);
        var order = inOrder(lock, repository);
        order.verify(lock).tryLock(30, TimeUnit.SECONDS);
        order.verify(repository).getFileAsStream(any(FileRequest.class));
        order.verify(repository).saveFile(saved.capture(), any(FileRequest.class));
        order.verify(lock).unlock();
        RsaKey replacement = SerializationUtils.deserialize(saved.getValue());
        assertEquals(2048, RsaUtils.getKeySize(replacement));
        assertNotEquals(weakKey.getPublicKey(), replacement.getPublicKey());
        assertEquals(replacement.getPublicKey(), RsaUtils.getRsaKey().getPublicKey());
    }

    @Test
    void keepsAnExistingStrongerKey() throws Exception {
        RsaKey strongKey = RsaUtils.createKeys(3072);
        store(strongKey);

        config.init();

        assertEquals(strongKey.getPublicKey(), RsaUtils.getRsaKey().getPublicKey());
        verify(repository, never()).saveFile(any(byte[].class), any(FileRequest.class));
        verify(lock).unlock();
    }

    @Test
    void createsAKeyWhenTheStoredObjectIsMissing() throws Exception {
        ErrorResponseException missingKey = storageError("NoSuchKey");
        when(repository.getFileAsStream(any(FileRequest.class))).thenThrow(missingKey);

        config.init();

        verify(repository).saveFile(any(byte[].class), any(FileRequest.class));
        assertEquals(2048, RsaUtils.getKeySize(RsaUtils.getRsaKey()));
    }

    @Test
    void leavesTheCurrentKeyUntouchedWhenReadingIsDenied() throws Exception {
        RsaKey cachedKey = RsaUtils.createKeys();
        ReflectionTestUtils.setField(RsaUtils.class, "rsaKey", cachedKey);
        ErrorResponseException failure = storageError("AccessDenied");
        when(repository.getFileAsStream(any(FileRequest.class))).thenThrow(failure);

        assertSame(failure, assertThrows(ErrorResponseException.class, config::init));

        verify(repository, never()).saveFile(any(byte[].class), any(FileRequest.class));
        verify(lock).unlock();
        assertSame(cachedKey, RsaUtils.getRsaKey());
    }

    @Test
    void leavesTheCurrentKeyUntouchedWhenSavingTheReplacementFails() throws Exception {
        RsaKey cachedKey = RsaUtils.createKeys();
        ReflectionTestUtils.setField(RsaUtils.class, "rsaKey", cachedKey);
        store(RsaUtils.createKeys(1024));
        IOException failure = new IOException("测试写入失败");
        when(repository.saveFile(any(byte[].class), any(FileRequest.class))).thenThrow(failure);

        assertSame(failure, assertThrows(IOException.class, config::init));

        verify(lock).unlock();
        assertSame(cachedKey, RsaUtils.getRsaKey());
    }

    private void store(RsaKey key) throws Exception {
        when(repository.getFileAsStream(any(FileRequest.class)))
                .thenReturn(new ByteArrayInputStream(SerializationUtils.serialize(key)));
    }

    private ErrorResponseException storageError(String code) {
        ErrorResponse response = mock(ErrorResponse.class);
        ErrorResponseException failure = mock(ErrorResponseException.class);
        when(response.code()).thenReturn(code);
        when(failure.errorResponse()).thenReturn(response);
        return failure;
    }
}
