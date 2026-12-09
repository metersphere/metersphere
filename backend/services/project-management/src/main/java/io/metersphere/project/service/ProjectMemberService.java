package io.metersphere.project.service;

import io.metersphere.project.domain.Project;
import io.metersphere.project.domain.ProjectExample;
import io.metersphere.project.dto.ProjectUserDTO;
import io.metersphere.project.mapper.ExtProjectMemberMapper;
import io.metersphere.project.mapper.ExtProjectUserRoleMapper;
import io.metersphere.project.mapper.ProjectMapper;
import io.metersphere.project.request.*;
import io.metersphere.sdk.constants.HttpMethodConstants;
import io.metersphere.sdk.constants.InternalUserRole;
import io.metersphere.sdk.constants.UserRoleEnum;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.sdk.util.BeanUtils;
import io.metersphere.sdk.util.JSON;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.domain.*;
import io.metersphere.system.dto.sdk.OptionDTO;
import io.metersphere.system.dto.user.UserExtendDTO;
import io.metersphere.system.log.constants.OperationLogModule;
import io.metersphere.system.log.constants.OperationLogType;
import io.metersphere.system.log.dto.LogDTO;
import io.metersphere.system.log.service.OperationLogService;
import io.metersphere.system.mapper.UserMapper;
import io.metersphere.system.mapper.UserRoleMapper;
import io.metersphere.system.mapper.UserRoleRelationMapper;
import io.metersphere.system.uid.IDGenerator;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * @author song-cc-rock
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ProjectMemberService {

    @Resource
    private UserRoleMapper userRoleMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private UserRoleRelationMapper userRoleRelationMapper;
    @Resource
    private ProjectMapper projectMapper;
    @Resource
    private ExtProjectMemberMapper extProjectMemberMapper;
    @Resource
    private OperationLogService operationLogService;
    @Resource
    private ExtProjectUserRoleMapper extProjectUserRoleMapper;

    /**
     * 获取成员列表
     *
     * @param request 请求参数
     * @return 成员列表
     */
    public List<ProjectUserDTO> listMember(ProjectMemberRequest request) {
        // 查询当前项目成员
        List<String> members = extProjectMemberMapper.listMember(request);
        if (CollectionUtils.isEmpty(members)) {
            return new ArrayList<>();
        }
        UserRoleRelationExample relationExample = new UserRoleRelationExample();
        relationExample.createCriteria().andSourceIdEqualTo(request.getProjectId()).andUserIdIn(members);
        List<UserRoleRelation> userRoleRelates = userRoleRelationMapper.selectByExample(relationExample);
        userRoleRelates.sort(Comparator.comparing(UserRoleRelation::getCreateTime).reversed());
        Map<String, List<String>> userRoleRelateMap = userRoleRelates.stream().collect(Collectors.groupingBy(UserRoleRelation::getUserId,
                Collectors.mapping(UserRoleRelation::getRoleId, Collectors.toList())));
        // 查询所有项目类型用户组
        UserRoleExample example = new UserRoleExample();
        example.createCriteria().andTypeEqualTo(UserRoleType.PROJECT.name());
        List<UserRole> roles = userRoleMapper.selectByExample(example);
        roles.forEach(role -> role.setName(ProjectUserRoleService.getRoleDisplayName(role)));
        Map<String, UserRole> roleMap = roles.stream().collect(Collectors.toMap(UserRole::getId, role -> role));
        List<ProjectUserDTO> projectUsers = new ArrayList<>();
        userRoleRelateMap.forEach((k, v) -> {
            ProjectUserDTO projectUser = new ProjectUserDTO();
            projectUser.setId(k);
            List<UserRole> userRoles = new ArrayList<>();
            v.forEach(roleId -> {
                UserRole role = roleMap.get(roleId);
                userRoles.add(role);
            });
            projectUser.setUserRoles(userRoles);
            projectUsers.add(projectUser);
        });
        // 设置用户信息
        List<String> uerIds = projectUsers.stream().map(ProjectUserDTO::getId).collect(Collectors.toList());
        UserExample userExample = new UserExample();
        userExample.createCriteria().andDeletedEqualTo(false).andIdIn(uerIds);
        List<User> users = userMapper.selectByExample(userExample);
        Map<String, User> userMap = users.stream().collect(Collectors.toMap(User::getId, user -> user));
        projectUsers.forEach(projectUser -> {
            User user = userMap.get(projectUser.getId());
            BeanUtils.copyBean(projectUser, user);
        });
        return projectUsers;
    }

    /**
     * 获取组织成员下拉选项
     *
     * @param projectId 项目ID
     * @return 项目成员下拉选项
     */
    public List<UserExtendDTO> getMemberOption(String projectId, String keyword) {
        Project project = projectMapper.selectByPrimaryKey(projectId);
        if (project == null) {
            return new ArrayList<>();
        }
        // 组织成员
        List<UserExtendDTO> orgMembers = extProjectMemberMapper.getMemberByOrg(project.getOrganizationId(), keyword);
        if (CollectionUtils.isEmpty(orgMembers)) {
            return new ArrayList<>();
        }
        // 设置是否是项目成员
        List<String> orgMemberIds = orgMembers.stream().map(UserExtendDTO::getId).toList();
        UserRoleRelationExample example = new UserRoleRelationExample();
        example.createCriteria().andUserIdIn(orgMemberIds).andSourceIdEqualTo(projectId).andOrganizationIdEqualTo(project.getOrganizationId());
        List<UserRoleRelation> projectRelations = userRoleRelationMapper.selectByExample(example);
        if (CollectionUtils.isEmpty(projectRelations)) {
            orgMembers.forEach(orgMember -> orgMember.setMemberFlag(false));
        } else {
            List<String> projectUsers = projectRelations.stream().map(UserRoleRelation::getUserId).distinct().toList();
            // 已经是项目成员的组织成员, 禁用
            orgMembers.forEach(orgMember -> orgMember.setMemberFlag(projectUsers.contains(orgMember.getId())));
        }
        return orgMembers;
    }

    /**
     * 获取项目用户组下拉选项
     *
     * @param projectId 项目ID
     * @return 用户组下拉选项
     */
    public List<OptionDTO> getRoleOption(String projectId) {
        UserRoleExample example = new UserRoleExample();
        example.createCriteria().andTypeEqualTo(UserRoleType.PROJECT.name())
                .andScopeIdIn(Arrays.asList(projectId, UserRoleEnum.GLOBAL.toString()));
        List<UserRole> userRoles = userRoleMapper.selectByExample(example);
        return userRoles.stream()
                .map(role -> new OptionDTO(role.getId(), ProjectUserRoleService.getRoleDisplayName(role)))
                .toList();
    }

    /**
     * 添加成员(项目)
     *
     * @param request       请求参数
     * @param currentUserId 当前用户ID
     */
    public void addMember(ProjectMemberAddRequest request, String currentUserId) {
        ProjectMemberAddRoleRequest roleRequest = new ProjectMemberAddRoleRequest();
        roleRequest.setProjectId(request.getProjectId());
        roleRequest.setRoleIds(request.getRoleIds());
        roleRequest.setSelectAll(false);
        roleRequest.setSelectIds(request.getUserIds());
        addMemberRole(roleRequest, currentUserId, OperationLogType.ADD.name(), "/project/member/add");
    }

    /**
     * 更新成员(项目)
     *
     * @param request       请求参数
     * @param currentUserId 当前用户ID
     */
    public void updateMember(ProjectMemberEditRequest request, String currentUserId, String path, String module) {
        // 操作记录
        List<LogDTO> logs = new ArrayList<>();
        // 项目不存在
        Project project = checkProjectExist(request.getProjectId());
        // 移除已经存在的用户组
        UserRoleRelationExample example = new UserRoleRelationExample();
        example.createCriteria().andSourceIdEqualTo(request.getProjectId())
                .andUserIdEqualTo(request.getUserId());
        // 旧的用户组关系, 操作记录使用
        List<UserRoleRelation> oldRelations = userRoleRelationMapper.selectByExample(example);
        userRoleRelationMapper.deleteByExample(example);
        // 添加新的用户组
        List<UserRoleRelation> relations = new ArrayList<>();
        request.getRoleIds().forEach(roleId -> {
            // 用户不存在或用户组不存在、或用户组不属于本项目(非项目级/非本项目或全局), 则不添加
            if (isUserOrRoleNotExist(request.getUserId(), roleId) || !isRoleAssignableToProject(roleId, request.getProjectId())) {
                return;
            }
            UserRoleRelation relation = new UserRoleRelation();
            relation.setId(IDGenerator.nextStr());
            relation.setUserId(request.getUserId());
            relation.setRoleId(roleId);
            relation.setSourceId(request.getProjectId());
            relation.setCreateTime(System.currentTimeMillis());
            relation.setCreateUser(currentUserId);
            relation.setOrganizationId(project.getOrganizationId());
            relations.add(relation);
        });
        if (!CollectionUtils.isEmpty(relations)) {
            userRoleRelationMapper.batchInsert(relations);
        }
        // 操作记录
        UserRoleExample roleExample = new UserRoleExample();
        roleExample.createCriteria().andIdIn(request.getRoleIds());
        List<UserRole> newRoles = userRoleMapper.selectByExample(roleExample);
        List<UserRole> oldRoles = new ArrayList<>();
        if (!CollectionUtils.isEmpty(oldRelations)) {
            List<String> oldRoleIds = oldRelations.stream().map(UserRoleRelation::getRoleId).toList();
            roleExample.clear();
            roleExample.createCriteria().andIdIn(oldRoleIds);
            oldRoles = userRoleMapper.selectByExample(roleExample);
        }
        setLog(request.getProjectId(), request.getUserId(), currentUserId, OperationLogType.UPDATE.name(), path, HttpMethodConstants.POST.name(), oldRoles, newRoles, logs, module);
        operationLogService.batchAdd(logs);
    }

    /**
     * 移除成员(项目)
     *
     * @param projectId 项目ID
     * @param userId    用户ID
     */
    public void removeMember(String projectId, String userId, String currentUserId) {
        // 操作记录
        List<LogDTO> logs = new ArrayList<>();
        // 项目不存在, 则不移除
        checkProjectExist(projectId);
        //判断用户是不是最后一个管理员  如果是  就报错
        UserRoleRelationExample userRoleRelationExample = new UserRoleRelationExample();
        userRoleRelationExample.createCriteria().andUserIdNotEqualTo(userId)
                .andSourceIdEqualTo(projectId)
                .andRoleIdEqualTo(InternalUserRole.PROJECT_ADMIN.getValue());
        if (userRoleRelationMapper.countByExample(userRoleRelationExample) == 0) {
            throw new MSException(Translator.get("keep_at_least_one_administrator"));
        }
        // 移除成员, 则移除该成员在该项目下的所有用户组
        UserRoleRelationExample example = new UserRoleRelationExample();
        example.createCriteria().andSourceIdEqualTo(projectId).andUserIdEqualTo(userId);
        userRoleRelationMapper.deleteByExample(example);
        // 操作记录
        setLog(projectId, userId, currentUserId, OperationLogType.DELETE.name(), "/project/member/remove", HttpMethodConstants.GET.name(), null, null, logs, OperationLogModule.PROJECT_MANAGEMENT_PERMISSION_MEMBER);
        operationLogService.batchAdd(logs);
    }

    /**
     * 批量添加成员至用户组(项目)
     *
     * @param request       请求参数
     * @param currentUserId 当前用户ID
     */
    public void addRole(ProjectMemberAddRoleRequest request, String currentUserId) {
        // 添加用户用户组(已经添加的用户组不再添加)
        addMemberRole(request, currentUserId, OperationLogType.UPDATE.name(), "/project/member/add-role");
    }

    /**
     * 处理成员及用户组关系, 并生成操作记录
     *
     * @param request       请求参数
     * @param currentUserId 创建人
     * @param operationType 操作记录类型
     * @param path          操作记录路径
     */
    public void addMemberRole(ProjectMemberAddRoleRequest request, String currentUserId, String operationType, String path) {
        // 操作记录
        List<LogDTO> logs = new ArrayList<>();
        // 项目不存在, 则不添加
        Project project = checkProjectExist(request.getProjectId());
        if (!request.isSelectAll() && CollectionUtils.isEmpty(request.getSelectIds())) {
            throw new MSException(Translator.get("user.not.empty"));
        }
        // 批量移除成员, 则移除该成员在该项目下的所有用户组
        List<String> userIds;
        if (request.isSelectAll()) {
            userIds = extProjectUserRoleMapper.getProjectRoleMemberIds(request);
            if (!CollectionUtils.isEmpty(request.getExcludeIds())) {
                userIds.removeAll(request.getExcludeIds());
            }
        } else {
            userIds = request.getSelectIds();
        }
        // 获取已经存在的用户组
        UserRoleRelationExample example = new UserRoleRelationExample();
        example.createCriteria().andSourceIdEqualTo(request.getProjectId())
                .andUserIdIn(userIds).andRoleIdIn(request.getRoleIds());
        List<UserRoleRelation> userRoleRelations = userRoleRelationMapper.selectByExample(example);
        Map<String, List<String>> existUserRelations = userRoleRelations.stream().collect(
                Collectors.groupingBy(UserRoleRelation::getUserId, Collectors.mapping(UserRoleRelation::getRoleId, Collectors.toList())));
        // 比较用户组是否已经存在, 如果不存在则添加
        List<UserRoleRelation> relations = new ArrayList<>();
        userIds.forEach(userId -> {
            AtomicBoolean isLog = new AtomicBoolean(false);
            // 追加的用户组ID, 操作记录使用
            List<String> roleIds = new ArrayList<>();
            request.getRoleIds().forEach(roleId -> {
                // 用户不存在或用户组不存在、或用户组不属于本项目(非项目级/非本项目或全局), 则不添加
                if (isUserOrRoleNotExist(userId, roleId) || !isRoleAssignableToProject(roleId, request.getProjectId())) {
                    return;
                }
                // 如果该用户已经添加至该用户组, 则不再添加
                if (existUserRelations.containsKey(userId) && existUserRelations.get(userId).contains(roleId)) {
                    return;
                }
                UserRoleRelation relation = new UserRoleRelation();
                relation.setId(IDGenerator.nextStr());
                relation.setUserId(userId);
                relation.setRoleId(roleId);
                relation.setSourceId(request.getProjectId());
                relation.setCreateTime(System.currentTimeMillis());
                relation.setCreateUser(currentUserId);
                relation.setOrganizationId(project.getOrganizationId());
                relations.add(relation);
                isLog.set(true);
                roleIds.add(roleId);
            });
            // 成员添加操作记录
            if (isLog.get()) {
                UserRoleExample roleExample = new UserRoleExample();
                roleExample.createCriteria().andIdIn(roleIds);
                List<UserRole> userRoles = userRoleMapper.selectByExample(roleExample);
                // 追加了哪些用户组
                setLog(request.getProjectId(), userId, currentUserId, operationType, path, HttpMethodConstants.POST.name(), null, userRoles, logs, OperationLogModule.PROJECT_MANAGEMENT_PERMISSION_MEMBER);
            }
        });
        if (!CollectionUtils.isEmpty(relations)) {
            userRoleRelationMapper.batchInsert(relations);
        }
        // 操作记录
        operationLogService.batchAdd(logs);
    }

    /**
     * 批量移除成员(项目)
     *
     * @param request 请求参数
     */
    public void batchRemove(ProjectMemberBatchDeleteRequest request, String currentUserId) {
        // 操作记录
        List<LogDTO> logs = new ArrayList<>();
        // 项目不存在, 则不移除
        checkProjectExist(request.getProjectId());
        if (!request.isSelectAll() && CollectionUtils.isEmpty(request.getSelectIds())) {
            throw new MSException(Translator.get("user.not.empty"));
        }
        // 批量移除成员, 则移除该成员在该项目下的所有用户组
        List<String>userIds;
        if (request.isSelectAll()) {
            userIds = extProjectUserRoleMapper.getProjectRoleMemberIds(request);
            if (!CollectionUtils.isEmpty(request.getExcludeIds())) {
                userIds.removeAll(request.getExcludeIds());
            }
        } else {
            userIds = request.getSelectIds();
        }
        UserRoleRelationExample example = new UserRoleRelationExample();
        example.createCriteria().andSourceIdEqualTo(request.getProjectId())
                .andUserIdIn(userIds);
        userRoleRelationMapper.deleteByExample(example);
        // 操作记录
        userIds.forEach(userId -> {
            // 操作记录
            setLog(request.getProjectId(), userId, currentUserId, OperationLogType.DELETE.name(), "/project/member/remove", HttpMethodConstants.GET.name(), null, null, logs, OperationLogModule.PROJECT_MANAGEMENT_PERMISSION_MEMBER);
        });
        operationLogService.batchAdd(logs);
    }

    /**
     * 获取项目评论下拉成员选项（仅 id 与 name）
     *
     * @param keyword       搜索关键字
     * @param projectId     项目ID
     * @param currentUserId 当前用户ID
     * @return 用户集合信息
     */
    public List<OptionDTO> selectCommentUser(String projectId, String keyword, String currentUserId) {
        checkProjectPermission(projectId, currentUserId);
        return extProjectMemberMapper.getCommentAtUserInfoByParam(projectId, keyword);
    }

    /**
     * 校验用户是否有项目的权限：系统管理员放行，其余用户必须是该项目的成员
     *
     * @param projectId 项目ID
     * @param userId    用户ID
     */
    private void checkProjectPermission(String projectId, String userId) {
        // 系统管理员不校验项目权限
        UserRoleRelationExample adminExample = new UserRoleRelationExample();
        adminExample.createCriteria().andUserIdEqualTo(userId).andRoleIdEqualTo(InternalUserRole.ADMIN.getValue());
        if (userRoleRelationMapper.countByExample(adminExample) > 0) {
            return;
        }
        // 项目不存在、已禁用或用户不是项目成员时，统一返回无权限，避免暴露项目是否存在
        ProjectExample projectExample = new ProjectExample();
        projectExample.createCriteria().andIdEqualTo(projectId).andEnableEqualTo(true);
        UserRoleRelationExample memberExample = new UserRoleRelationExample();
        memberExample.createCriteria().andSourceIdEqualTo(projectId).andUserIdEqualTo(userId);
        if (CollectionUtils.isEmpty(projectMapper.selectByExample(projectExample))
                || userRoleRelationMapper.countByExample(memberExample) == 0) {
            throw new MSException(Translator.get("check_owner_case"));
        }
    }

    /**
     * 查看项目是否存在
     *
     * @param projectId 项目ID
     */
    private Project checkProjectExist(String projectId) {
        Project project = projectMapper.selectByPrimaryKey(projectId);
        if (project == null) {
            throw new MSException(Translator.get("project_not_exist"));
        }
        return project;
    }

    /**
     * 查看用户或用户组是否存在
     *
     * @param userId 用户ID
     * @param roleId 用户组ID
     * @return 是否存在
     */
    private boolean isUserOrRoleNotExist(String userId, String roleId) {
        UserExample example = new UserExample();
        example.createCriteria().andIdEqualTo(userId).andDeletedEqualTo(false);
        return CollectionUtils.isEmpty(userMapper.selectByExample(example)) || userRoleMapper.selectByPrimaryKey(roleId) == null;
    }

    /**
     * 校验用户组是否可作为项目角色分配给指定项目。
     * 仅允许：类型为项目级(PROJECT) 且 归属为当前项目或全局(global) 的用户组，
     * 避免项目管理员通过分配系统级/组织级或其他项目的用户组实现越权提升。
     *
     * @param roleId    用户组ID
     * @param projectId 项目ID
     * @return 是否可分配
     */
    private boolean isRoleAssignableToProject(String roleId, String projectId) {
        UserRole userRole = userRoleMapper.selectByPrimaryKey(roleId);
        if (userRole == null || !UserRoleType.PROJECT.name().equals(userRole.getType())) {
            return false;
        }
        return Objects.equals(userRole.getScopeId(), projectId)
                || Objects.equals(userRole.getScopeId(), UserRoleEnum.GLOBAL.toString());
    }

    /**
     * 操作记录
     *
     * @param projectId    项目ID
     * @param memberId     成员ID
     * @param createUserId 创建用户
     * @param type         操作类型
     * @param path         路径
     * @param method       请求方法
     * @param logs         日志集合
     */
    private void setLog(String projectId, String memberId, String createUserId, String type, String path, String method, Object originalVal, Object modifiedVal, List<LogDTO> logs, String module) {
        Project project = projectMapper.selectByPrimaryKey(projectId);
        User user = userMapper.selectByPrimaryKey(memberId);
        LogDTO dto = new LogDTO(
                projectId,
                project.getOrganizationId(),
                memberId,
                createUserId,
                type,
                module,
                user.getName());
        dto.setPath(path);
        dto.setMethod(method);
        dto.setOriginalValue(JSON.toJSONBytes(originalVal));
        dto.setModifiedValue(JSON.toJSONBytes(modifiedVal));
        logs.add(dto);
    }
}
