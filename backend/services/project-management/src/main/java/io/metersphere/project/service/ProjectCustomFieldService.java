package io.metersphere.project.service;

import io.metersphere.project.domain.Project;
import io.metersphere.sdk.constants.PermissionConstants;
import io.metersphere.sdk.constants.TemplateScopeType;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.dto.sdk.CustomFieldDTO;
import io.metersphere.system.dto.sdk.request.CustomFieldOptionRequest;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.system.domain.CustomField;
import io.metersphere.system.service.BaseCustomFieldService;
import io.metersphere.system.service.PermissionCheckService;
import io.metersphere.system.utils.SessionUtils;
import jakarta.annotation.Resource;
import org.apache.shiro.authz.UnauthorizedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static io.metersphere.project.enums.result.ProjectResultCode.PROJECT_TEMPLATE_PERMISSION;

/**
 * @author jianxing
 * @date : 2023-8-29
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ProjectCustomFieldService extends BaseCustomFieldService {

    @Resource
    private PermissionCheckService permissionCheckService;

    @Override
    public List<CustomFieldDTO> list(String projectId, String scene) {
        checkProjectPermission(projectId, PermissionConstants.PROJECT_TEMPLATE_READ);
        return super.list(projectId, scene);
    }

    @Override
    public CustomFieldDTO getCustomFieldDTOWithCheck(String id) {
        CustomField customField = checkResourceExist(id);
        checkFieldProjectPermission(customField, PermissionConstants.PROJECT_TEMPLATE_READ);
        return toCustomFieldDTO(customField);
    }

    @Override
    public CustomField add(CustomField customField, List<CustomFieldOptionRequest> options) {
        Project project = checkProjectPermission(customField.getScopeId(), PermissionConstants.PROJECT_TEMPLATE_ADD);
        checkProjectTemplateEnable(project.getOrganizationId(), customField.getScene());
        customField.setScopeType(TemplateScopeType.PROJECT.name());
        return super.add(customField, options);
    }

    @Override
    public CustomField update(CustomField customField, List<CustomFieldOptionRequest> options) {
        CustomField originCustomField = checkResourceExist(customField.getId());
        Project project = checkFieldProjectPermission(originCustomField, PermissionConstants.PROJECT_TEMPLATE_UPDATE);
        if (originCustomField.getInternal()) {
            // 内置字段不能修改名字
            customField.setName(null);
        }
        customField.setScopeId(originCustomField.getScopeId());
        customField.setScene(originCustomField.getScene());
        checkProjectTemplateEnable(project.getOrganizationId(), originCustomField.getScene());
        return super.update(customField, options);
    }

    @Override
    public void delete(String id) {
        CustomField customField = checkResourceExist(id);
        Project project = checkFieldProjectPermission(customField, PermissionConstants.PROJECT_TEMPLATE_DELETE);
        checkInternal(customField);
        checkProjectTemplateEnable(project.getOrganizationId(), customField.getScene());
        super.delete(id);
    }

    Project checkFieldProjectPermission(CustomField customField, String permission) {
        if (!TemplateScopeType.PROJECT.name().equals(customField.getScopeType())) {
            throw new UnauthorizedException(Translator.get("check_owner_case"));
        }
        return checkProjectPermission(customField.getScopeId(), permission);
    }

    Project checkProjectPermission(String projectId, String permission) {
        Project project = ProjectService.checkResourceExist(projectId);
        String userId = SessionUtils.getUserId();
        if (userId == null || !permissionCheckService.userHasSourcePermission(userId, project.getId(), permission, UserRoleType.PROJECT.name())) {
            throw new UnauthorizedException(Translator.get("check_owner_case"));
        }
        return project;
    }

    private void checkProjectTemplateEnable(String orgId, String scene) {
        if (isOrganizationTemplateEnable(orgId, scene)) {
            throw new MSException(PROJECT_TEMPLATE_PERMISSION);
        }
    }
}