package io.metersphere.system.config;

import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.system.dto.permission.Permission;
import io.metersphere.system.dto.permission.PermissionDefinitionItem;
import lombok.Getter;
import org.apache.commons.collections4.CollectionUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static io.metersphere.sdk.constants.PermissionConstants.ORGANIZATION_TASK_CENTER_READ;
import static io.metersphere.sdk.constants.PermissionConstants.ORGANIZATION_TASK_CENTER_READ_STOP;

public class PermissionCache {
    @Getter
    private List<PermissionDefinitionItem> permissionDefinition;
    private Set<String> configurableOrganizationPermissions = Set.of();

    public void setPermissionDefinition(List<PermissionDefinitionItem> permissionDefinition) {
        configurableOrganizationPermissions = CollectionUtils.emptyIfNull(permissionDefinition).stream()
                .filter(root -> UserRoleType.ORGANIZATION.name().equals(root.getType()))
                .flatMap(root -> CollectionUtils.emptyIfNull(root.getChildren()).stream())
                .flatMap(child -> CollectionUtils.emptyIfNull(child.getPermissions()).stream())
                .map(Permission::getId)
                .collect(Collectors.toUnmodifiableSet());
        this.permissionDefinition = permissionDefinition;
    }

    public boolean isConfigurableOrganizationPermission(String permissionId) {
        return permissionId != null && configurableOrganizationPermissions.contains(permissionId);
    }

    public boolean isOrganizationPermission(String permissionId) {
        // 旧任务中心权限仍用于鉴权，但权限设置菜单不展示这两项。
        return isConfigurableOrganizationPermission(permissionId)
                || ORGANIZATION_TASK_CENTER_READ.equals(permissionId)
                || ORGANIZATION_TASK_CENTER_READ_STOP.equals(permissionId);
    }
}
