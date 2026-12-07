package io.metersphere.system.service;

import io.metersphere.sdk.constants.HttpMethodConstants;
import io.metersphere.sdk.constants.OperationLogConstants;
import io.metersphere.sdk.util.JSON;
import io.metersphere.system.domain.UserKey;
import io.metersphere.system.dto.UserKeyDTO;
import io.metersphere.system.dto.builder.LogDTOBuilder;
import io.metersphere.system.log.constants.OperationLogModule;
import io.metersphere.system.log.constants.OperationLogType;
import io.metersphere.system.log.dto.LogDTO;
import io.metersphere.system.mapper.UserKeyMapper;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(rollbackFor = Exception.class)
public class UserKeyLogService {

    private static final String MASK = "******";

    @Resource
    private UserKeyMapper userKeyMapper;

    /**
     * 对 accessKey 做部分掩码，保留少量前缀用于审计定位，避免日志中留存完整的密钥
     */
    public static String maskAccessKey(String accessKey) {
        if (StringUtils.isBlank(accessKey)) {
            return accessKey;
        }
        int keep = Math.min(4, accessKey.length());
        return accessKey.substring(0, keep) + MASK;
    }

    /**
     * 生成用于操作日志的安全快照：隐藏 secretKey，并对 accessKey 做掩码，避免日志泄露密钥
     */
    public static byte[] toSafeLogValue(UserKey userKey) {
        UserKey safe = new UserKey();
        safe.setId(userKey.getId());
        safe.setCreateUser(userKey.getCreateUser());
        safe.setAccessKey(maskAccessKey(userKey.getAccessKey()));
        safe.setSecretKey(MASK);
        safe.setCreateTime(userKey.getCreateTime());
        safe.setEnable(userKey.getEnable());
        safe.setForever(userKey.getForever());
        safe.setExpireTime(userKey.getExpireTime());
        safe.setDescription(userKey.getDescription());
        return JSON.toJSONBytes(safe);
    }

    public LogDTO deleteLog(String id) {
        UserKey userkey = userKeyMapper.selectByPrimaryKey(id);
        if (userkey != null) {
            LogDTO dto = LogDTOBuilder.builder()
                    .projectId(OperationLogConstants.SYSTEM)
                    .organizationId(OperationLogConstants.SYSTEM)
                    .type(OperationLogType.DELETE.name())
                    .module(OperationLogModule.PERSONAL_INFORMATION_APIKEYS)
                    .method(HttpMethodConstants.GET.name())
                    .path("/user/api/key/delete")
                    .sourceId(id)
                    .content(maskAccessKey(userkey.getAccessKey()))
                    .originalValue(toSafeLogValue(userkey))
                    .build().getLogDTO();
            return dto;
        }
        return null;
    }

    public LogDTO updateLog(UserKeyDTO userKeyDTO) {
        UserKey userkey = userKeyMapper.selectByPrimaryKey(userKeyDTO.getId());
        if (userkey != null) {
            LogDTO dto = LogDTOBuilder.builder()
                    .projectId(OperationLogConstants.SYSTEM)
                    .organizationId(OperationLogConstants.SYSTEM)
                    .type(OperationLogType.UPDATE.name())
                    .module(OperationLogModule.PERSONAL_INFORMATION_APIKEYS)
                    .method(HttpMethodConstants.POST.name())
                    .path("/user/api/key/update")
                    .sourceId(userkey.getId())
                    .content(maskAccessKey(userkey.getAccessKey()))
                    .originalValue(toSafeLogValue(userkey))
                    .build().getLogDTO();
            return dto;
        }
        return null;
    }

    public LogDTO enableLog(String id) {
        UserKey userkey = userKeyMapper.selectByPrimaryKey(id);
        if (userkey != null) {
            LogDTO dto = LogDTOBuilder.builder()
                    .projectId(OperationLogConstants.SYSTEM)
                    .organizationId(OperationLogConstants.SYSTEM)
                    .type(OperationLogType.UPDATE.name())
                    .module(OperationLogModule.PERSONAL_INFORMATION_APIKEYS)
                    .method(HttpMethodConstants.GET.name())
                    .path("/user/api/key/enable")
                    .sourceId(id)
                    .content(maskAccessKey(userkey.getAccessKey()))
                    .originalValue(toSafeLogValue(userkey))
                    .build().getLogDTO();
            return dto;
        }
        return null;
    }

    public LogDTO disableLog(String id) {
        UserKey userkey = userKeyMapper.selectByPrimaryKey(id);
        if (userkey != null) {
            LogDTO dto = LogDTOBuilder.builder()
                    .projectId(OperationLogConstants.SYSTEM)
                    .organizationId(OperationLogConstants.SYSTEM)
                    .type(OperationLogType.UPDATE.name())
                    .module(OperationLogModule.PERSONAL_INFORMATION_APIKEYS)
                    .method(HttpMethodConstants.GET.name())
                    .path("/user/api/key/disable")
                    .sourceId(id)
                    .content(maskAccessKey(userkey.getAccessKey()))
                    .originalValue(toSafeLogValue(userkey))
                    .build().getLogDTO();
            return dto;
        }
        return null;
    }

}
