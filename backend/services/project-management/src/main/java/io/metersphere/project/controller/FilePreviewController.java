package io.metersphere.project.controller;

import io.metersphere.project.dto.filemanagement.response.FileInformationResponse;
import io.metersphere.project.service.FileMetadataService;
import io.metersphere.sdk.constants.PermissionConstants;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.system.service.PermissionCheckService;
import io.metersphere.system.utils.SessionUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "项目管理-文件预览")
@RestController
@RequestMapping("/file/preview")
public class FilePreviewController {

    @Resource
    private FileMetadataService fileMetadataService;
    @Resource
    private PermissionCheckService permissionCheckService;


    @GetMapping(value = "/original/{userId}/{fileId}")
    @Operation(summary = "预览原图")
    public ResponseEntity<byte[]> originalImg(@PathVariable String userId, @PathVariable String fileId) throws Exception {
        String currentUserId = resolveAuthenticatedUser(userId);
        FileInformationResponse fileInformationResponse = fileMetadataService.getFileInformation(fileId);
        if (StringUtils.isEmpty(fileInformationResponse.getId())
                || !permissionCheckService.userHasSourcePermission(currentUserId, fileInformationResponse.getProjectId(), PermissionConstants.PROJECT_FILE_MANAGEMENT_READ_DOWNLOAD, UserRoleType.PROJECT.name())) {
            // 授权失败与文件不存在返回完全一致的错误，避免通过错误信息枚举文件是否存在
            throw new MSException("http_result_forbidden");
        }
        return fileMetadataService.downloadById(fileId, fileInformationResponse.getProjectId());
    }

    @GetMapping(value = "/compressed/{userId}/{fileId}")
    @Operation(summary = "预览缩略图")
    public ResponseEntity<byte[]> compressedImg(@PathVariable String userId, @PathVariable String fileId) throws Exception {
        String currentUserId = resolveAuthenticatedUser(userId);
        FileInformationResponse fileInformationResponse = fileMetadataService.getFileInformation(fileId);
        if (StringUtils.isEmpty(fileInformationResponse.getId())
                || !permissionCheckService.userHasSourcePermission(currentUserId, fileInformationResponse.getProjectId(), PermissionConstants.PROJECT_FILE_MANAGEMENT_READ, UserRoleType.PROJECT.name())) {
            // 授权失败与文件不存在返回完全一致的错误，避免通过错误信息枚举文件是否存在
            throw new MSException("http_result_forbidden");
        }
        return fileMetadataService.downloadPreviewImgById(fileId, fileInformationResponse.getProjectId());
    }

    /**
     * 校验预览请求的身份并返回已认证用户。
     * 预览接口匿名暴露（供富文本 &lt;img&gt; 场景），但授权必须以真实的登录用户为准，不能信任路径中的 userId，
     * 否则未认证攻击者可伪造 userId（如超级管理员）越权读取其他项目/组织的文件。
     * 这里要求请求已认证，且登录用户与路径 userId 一致，否则一律拒绝。
     *
     * @param userId 路径中的用户ID
     * @return 已认证的当前登录用户ID
     */
    private String resolveAuthenticatedUser(String userId) {
        String currentUserId = SessionUtils.getUserId();
        if (currentUserId == null || !Strings.CS.equals(currentUserId, userId)) {
            throw new MSException("http_result_forbidden");
        }
        return currentUserId;
    }
}
