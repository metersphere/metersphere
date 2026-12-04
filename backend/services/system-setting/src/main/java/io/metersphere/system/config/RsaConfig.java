package io.metersphere.system.config;


import io.metersphere.sdk.constants.DefaultRepositoryDir;
import io.metersphere.sdk.file.FileRequest;
import io.metersphere.sdk.file.MinioRepository;
import io.metersphere.sdk.util.RsaKey;
import io.metersphere.sdk.util.RsaUtils;
import io.minio.MinioClient;
import io.minio.errors.ErrorResponseException;
import jakarta.annotation.PostConstruct;
import org.apache.commons.lang3.SerializationUtils;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Configuration;

import java.io.InputStream;
import java.util.concurrent.TimeUnit;

@Configuration
public class RsaConfig {
    private final MinioClient client;
    private final MinioRepository fileRepository;
    private final RedissonClient redissonClient;

    RsaConfig(MinioClient client, MinioRepository fileRepository, RedissonClient redissonClient) {
        this.client = client;
        this.fileRepository = fileRepository;
        this.redissonClient = redissonClient;
    }

    @PostConstruct
    public void init() throws Exception {
        FileRequest request = new FileRequest();
        request.setFileName("rsa.key");
        request.setFolder(DefaultRepositoryDir.getSystemRootDir());
        fileRepository.init(client);

        RLock lock = redissonClient.getLock("metersphere:rsa-key-init");
        if (!lock.tryLock(30, TimeUnit.SECONDS)) {
            throw new IllegalStateException("获取 RSA 密钥初始化锁超时");
        }
        try {
            RsaKey rsaKey = readKey(request);
            if (rsaKey == null || RsaUtils.getKeySize(rsaKey) < RsaUtils.MINIMUM_KEY_SIZE) {
                rsaKey = RsaUtils.createKeys();
                fileRepository.saveFile(SerializationUtils.serialize(rsaKey), request);
            }
            RsaUtils.setRsaKey(rsaKey);
        } finally {
            lock.unlock();
        }
    }

    private RsaKey readKey(FileRequest request) throws Exception {
        try (InputStream input = fileRepository.getFileAsStream(request)) {
            if (SerializationUtils.deserialize(input) instanceof RsaKey rsaKey) {
                return rsaKey;
            }
            throw new IllegalStateException("存储的 RSA 密钥格式无效");
        } catch (ErrorResponseException e) {
            if (!"NoSuchKey".equals(e.errorResponse().code())) {
                throw e;
            }
            return null;
        }
    }
}
