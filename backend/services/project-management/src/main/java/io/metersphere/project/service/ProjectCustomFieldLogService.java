package io.metersphere.project.service;

import io.metersphere.project.domain.Project;
import io.metersphere.sdk.constants.PermissionConstants;
import io.metersphere.sdk.constants.TemplateScene;
import io.metersphere.sdk.util.EnumValidator;
import io.metersphere.system.log.dto.LogDTO;
import io.metersphere.system.dto.sdk.request.CustomFieldUpdateRequest;
import io.metersphere.sdk.util.JSON;
import io.metersphere.system.domain.CustomField;
import io.metersphere.system.log.constants.OperationLogModule;
import io.metersphere.system.log.constants.OperationLogType;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * @author jianxing
 * @date : 2023-8-29
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ProjectCustomFieldLogService {

    @Resource
    private ProjectCustomFieldService projectCustomFieldService;

    public LogDTO addLog(CustomFieldUpdateRequest request) {
        Project project = projectCustomFieldService.checkProjectPermission(request.getScopeId(), PermissionConstants.PROJECT_TEMPLATE_ADD);
        LogDTO dto = new LogDTO(
                project.getId(),
                project.getOrganizationId(),
                null,
                null,
                OperationLogType.ADD.name(),
                getOperationLogModule(request.getScene()),
                request.getName());
        dto.setOriginalValue(JSON.toJSONBytes(request));
        return dto;
    }

    public String getOperationLogModule(String scene) {
        TemplateScene templateScene = EnumValidator.validateEnum(TemplateScene.class, scene);
        return switch (templateScene) {
            case API -> OperationLogModule.PROJECT_MANAGEMENT_TEMPLATE_API_FIELD;
            case FUNCTIONAL -> OperationLogModule.PROJECT_MANAGEMENT_TEMPLATE_FUNCTIONAL_FIELD;
            case UI -> OperationLogModule.PROJECT_MANAGEMENT_TEMPLATE_UI_FIELD;
            case BUG -> OperationLogModule.PROJECT_MANAGEMENT_TEMPLATE_BUG_FIELD;
            case TEST_PLAN -> OperationLogModule.PROJECT_MANAGEMENT_TEMPLATE_TEST_PLAN_FIELD;
            case null, default -> null;
        };
    }

    public LogDTO updateLog(CustomFieldUpdateRequest request) {
        CustomField customField = projectCustomFieldService.checkResourceExist(request.getId());
        Project project = projectCustomFieldService.checkFieldProjectPermission(customField, PermissionConstants.PROJECT_TEMPLATE_UPDATE);
        LogDTO dto = new LogDTO(
                project.getId(),
                project.getOrganizationId(),
                customField.getId(),
                null,
                OperationLogType.UPDATE.name(),
                getOperationLogModule(customField.getScene()),
                customField.getName());
        dto.setOriginalValue(JSON.toJSONBytes(customField));
        return dto;
    }

    public LogDTO deleteLog(String id) {
        CustomField customField = projectCustomFieldService.checkResourceExist(id);
        Project project = projectCustomFieldService.checkFieldProjectPermission(customField, PermissionConstants.PROJECT_TEMPLATE_DELETE);
        LogDTO dto = new LogDTO(
                project.getId(),
                project.getOrganizationId(),
                customField.getId(),
                null,
                OperationLogType.DELETE.name(),
                getOperationLogModule(customField.getScene()),
                customField.getName());
        dto.setOriginalValue(JSON.toJSONBytes(customField));
        return dto;
    }
}