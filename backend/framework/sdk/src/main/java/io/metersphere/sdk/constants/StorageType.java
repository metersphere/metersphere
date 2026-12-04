package io.metersphere.sdk.constants;

import org.apache.commons.lang3.Strings;

public enum StorageType {

    MINIO, GIT, LOCAL;

    public static boolean isGit(String storage) {
        return Strings.CI.equals(GIT.name(), storage);
    }
}
