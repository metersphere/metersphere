package io.metersphere.system.utils;

import io.metersphere.system.log.constants.OperationLogType;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;

@Data
public class CheckLogModel {
    private String resourceId;
    private OperationLogType operationType;
    private String url;


    public CheckLogModel(String resourceId, OperationLogType operationType, String url) {
        this.resourceId = resourceId;
        this.operationType = operationType;
        this.url = formatLogUrl(url);
    }

    private String formatLogUrl(String url) {
        if (Strings.CS.endsWith(url, "/%s")) {
            return StringUtils.substring(url, 0, url.length() - 3);
        } else {
            return url;
        }
    }
}