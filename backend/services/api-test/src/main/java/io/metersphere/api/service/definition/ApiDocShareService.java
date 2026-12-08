package io.metersphere.api.service.definition;

import io.metersphere.api.domain.ApiDocShare;
import io.metersphere.api.domain.ApiDocShareExample;
import io.metersphere.api.dto.definition.ApiDefinitionDTO;
import io.metersphere.api.dto.definition.ApiDocShareDTO;
import io.metersphere.api.dto.definition.ApiDocShareDetail;
import io.metersphere.api.dto.definition.request.*;
import io.metersphere.api.mapper.ApiDocShareMapper;
import io.metersphere.api.mapper.ExtApiDefinitionMapper;
import io.metersphere.api.mapper.ExtApiDocShareMapper;
import io.metersphere.api.service.ApiTestService;
import io.metersphere.project.domain.Project;
import io.metersphere.project.mapper.ProjectMapper;
import io.metersphere.sdk.constants.MsAssertionCondition;
import io.metersphere.sdk.dto.CombineCondition;
import io.metersphere.sdk.dto.CombineSearch;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.sdk.util.BeanUtils;
import io.metersphere.sdk.util.SubListUtils;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.dto.ProtocolDTO;
import io.metersphere.system.dto.sdk.BaseTreeNode;
import io.metersphere.system.service.UserToolService;
import io.metersphere.system.uid.IDGenerator;
import jakarta.annotation.Resource;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.ListUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author song-cc-rock
 */

@Service
@Transactional(rollbackFor = Exception.class)
public class ApiDocShareService {

	@Resource
	private UserToolService userToolService;
	@Resource
	private ExtApiDefinitionMapper extApiDefinitionMapper;
	@Resource
	private ApiDocShareMapper apiDocShareMapper;
	@Resource
	private ExtApiDocShareMapper extApiDocShareMapper;
	@Resource
	private ApiDefinitionModuleService apiDefinitionModuleService;
	@Resource
	private ApiDefinitionExportService apiDefinitionExportService;
	@Resource
	private ApiDefinitionService apiDefinitionService;
	@Resource
	private ApiTestService apiTestService;

	public static final String RANGE_ALL = "ALL";
	@Autowired
	private ProjectMapper projectMapper;

	/**
	 * 分页获取分享列表
	 * @param request 分页请求参数
	 * @return 分享列表
	 */
	public List<ApiDocShareDTO> list(ApiDocSharePageRequest request) {
		List<ApiDocShareDTO> shareList = extApiDocShareMapper.list(request);
		if (CollectionUtils.isEmpty(shareList)) {
			return new ArrayList<>();
		}
		return buildApiShareExtra(shareList);
	}

	/**
	 * 创建分享
	 * @param request 请求参数
	 * @param currentUser 当前用户
	 * @return 分享
	 */
	public ApiDocShare create(ApiDocShareEditRequest request, String currentUser) {
		checkDuplicateName(request);
		ApiDocShare docShare = new ApiDocShare();
		BeanUtils.copyBean(docShare, request);
		docShare.setId(IDGenerator.nextStr());
		docShare.setCreateUser(currentUser);
		docShare.setCreateTime(System.currentTimeMillis());
		docShare.setUpdateUser(currentUser);
		docShare.setUpdateTime(System.currentTimeMillis());
		docShare.setInvalidTime(request.getInvalidTime() == 0 ? Long.MAX_VALUE : request.getInvalidTime());
		apiDocShareMapper.insert(docShare);
		return docShare;
	}

	/**
	 * 更新分享
	 * @param request 请求参数
	 * @return 分享
	 */
	public ApiDocShare update(ApiDocShareEditRequest request, String currentUser) {
		checkExit(request.getId());
		checkDuplicateName(request);
		ApiDocShare docShare = new ApiDocShare();
		BeanUtils.copyBean(docShare, request);
		docShare.setUpdateUser(currentUser);
		docShare.setUpdateTime(System.currentTimeMillis());
		docShare.setInvalidTime(request.getInvalidTime() == 0 ? Long.MAX_VALUE : request.getInvalidTime());
		apiDocShareMapper.updateByPrimaryKeySelective(docShare);
		return docShare;
	}

	/**
	 * 删除分享
	 * @param id 分享ID
	 */
	public void delete(String id) {
		checkExit(id);
		apiDocShareMapper.deleteByPrimaryKey(id);
	}

	/**
	 * 检查分享密码
	 * @param request 校验请求参数
	 * @return 是否正确
	 */
	public Boolean check(ApiDocShareCheckRequest request) {
		ApiDocShare docShare = checkExit(request.getDocShareId());
		if (StringUtils.isBlank(docShare.getPassword())) {
			return true;
		}
		return Strings.CS.equals(docShare.getPassword(), request.getPassword());
	}

	/**
	 * 获取分享详情
	 * @param id 分享ID
	 * @return 分享详情
	 */
	public ApiDocShareDetail detail(String id) {
		ApiDocShare docShare = checkExit(id);
		Project project = projectMapper.selectByPrimaryKey(docShare.getProjectId());
		ApiDocShareDetail detail = ApiDocShareDetail.builder().allowExport(docShare.getAllowExport()).isPrivate(docShare.getIsPrivate()).projectName(project.getName()).build();
		detail.setInvalid(isInvalid(docShare));
		return detail;
	}

	/**
	 * 查询分享左侧模块树
	 * @param request 请求参数
	 * @return 模块树节点数量
	 */
	public List<BaseTreeNode> getShareTree(ApiDocShareModuleRequest request) {
		ApiDocShare docShare = checkSharePermission(request.getShareId(), request.getPassword());
		request.setProjectId(docShare.getProjectId());
		return apiDefinitionModuleService.getTree(buildModuleParam(request, docShare), false, true);
	}

	/**
	 * 查询分享左侧模块树节点数量
	 * @param request 请求参数
	 * @return 模块树节点数量
	 */
	public Map<String, Long> getShareTreeCount(ApiDocShareModuleRequest request) {
		ApiDocShare docShare = checkSharePermission(request.getShareId(), request.getPassword());
		request.setProjectId(docShare.getProjectId());
		return apiDefinitionModuleService.moduleCount(buildModuleParam(request, docShare), false);
	}

	/**
	 * 导出接口定义
	 * @param request 请求参数
	 * @param type 类型
	 * @param currentUser 当前用户
	 * @return 接口定义导出返回
	 */
	public String export(ApiDocShareExportRequest request, String type, String currentUser) {
		ApiDocShare docShare = checkSharePermission(request.getShareId(), request.getPassword());
		if (!Boolean.TRUE.equals(docShare.getAllowExport())) {
			throw new MSException(Translator.get("api_doc_share.not_allow_export"));
		}
		request.setProjectId(docShare.getProjectId());
		if (request.isSelectAll()) {
			request.setSelectAll(false);
			request.setSelectIds(getShareIdsByParam(docShare));
		} else {
			// 只允许导出分享范围内的接口, 防止通过 selectIds 越权导出其他项目或组织的接口定义
			List<String> selectIds = request.getSelectIds() == null
					? Collections.emptyList()
					: request.getSelectIds().stream().distinct().toList();
			List<String> rangeIds = getShareIdsByParam(docShare, selectIds);
			if (rangeIds.isEmpty()) {
				throw new MSException(Translator.get("api_definition_not_exist"));
			}
			request.setSelectIds(rangeIds);
		}
		return apiDefinitionExportService.exportApiDefinition(request, type, currentUser);
	}

	public ApiDefinitionDTO getShareApiDefinition(String id, String shareId, String password) {
		ApiDocShare docShare = checkSharePermission(shareId, password);
		if (!getShareIdsByParam(docShare).contains(id)) {
			throw new MSException(Translator.get("api_definition_not_exist"));
		}
		return apiDefinitionService.get(id, docShare.getCreateUser());
	}

	/**
	 * 获取接口定义的协议脚本
	 * @param id 接口定义ID
	 * @param orgId 组织ID
	 * @return 协议脚本
	 */
	public Object getApiProtocolScript(String id, String orgId) {
		ApiDefinitionDTO apiDefinitionDTO = apiDefinitionService.get(id, "admin");
		List<ProtocolDTO> protocols = apiTestService.getProtocols(orgId);
		List<ProtocolDTO> noHttpProtocols = protocols.stream().filter(protocol -> !Strings.CS.equals(protocol.getProtocol(), "HTTP")).toList();
		Map<String, String> protocolMap = noHttpProtocols.stream().collect(Collectors.toMap(ProtocolDTO::getProtocol, ProtocolDTO::getPluginId));
		if (!protocolMap.containsKey(apiDefinitionDTO.getProtocol())) {
			return null;
		}
		return apiTestService.getApiProtocolScript(protocolMap.get(apiDefinitionDTO.getProtocol()));
	}

	/**
	 * 构建分享额外信息
	 * @param docShares 分享列表
	 * @return 分享列表
	 */
	public List<ApiDocShareDTO> buildApiShareExtra(List<ApiDocShareDTO> docShares) {
		List<String> distinctCreateUserIds = docShares.stream().map(ApiDocShareDTO::getCreateUser).distinct().toList();
		List<String> distinctUpdateUserIds = docShares.stream().map(ApiDocShareDTO::getUpdateUser).distinct().toList();
		Map<String, String> userMap = userToolService.getUserMapByIds(ListUtils.union(distinctCreateUserIds, distinctUpdateUserIds));
		docShares.forEach(docShare -> {
			if (docShare.getInvalidTime() == Long.MAX_VALUE) {
				docShare.setInvalidTime(0L);
			}
			docShare.setInvalid(docShare.getInvalidTime() != null && docShare.getInvalidTime() != 0 && docShare.getInvalidTime() < System.currentTimeMillis());
			docShare.setApiShareNum(countApiShare(docShare));
			docShare.setCreateUserName(userMap.get(docShare.getCreateUser()));
			docShare.setUpdateUserName(userMap.get(docShare.getUpdateUser()));

		});
		return docShares;
	}

	/**
	 * 统计接口访范围分享接口数量
	 * @param docShare 接口分享
	 * @return 数量
	 */
	public Integer countApiShare(ApiDocShareDTO docShare) {
		List<String> shareIds = getShareIdsByParam(docShare);
		return CollectionUtils.isEmpty(shareIds) ? 0 : shareIds.size();
	}

	/**
	 * 根据分享信息获取分享的定义ID集合
	 * @param docShare 分享信息
	 * @return 分享的定义ID集合
	 */
	public List<String> getShareIdsByParam(ApiDocShare docShare) {
		return extApiDefinitionMapper.getIdsByShareParam(docShare, getRangeValues(docShare, "MODULE"), getRangeValues(docShare, "TAG"));
	}

	/**
	 * 从候选ID中筛选出属于分享范围的接口ID, 内存占用只与候选数量相关
	 * @param docShare 分享信息
	 * @param candidateIds 候选接口ID
	 * @return 属于分享范围的接口ID
	 */
	private List<String> getShareIdsByParam(ApiDocShare docShare, List<String> candidateIds) {
		if (CollectionUtils.isEmpty(candidateIds)) {
			return Collections.emptyList();
		}
		List<String> moduleIds = getRangeValues(docShare, "MODULE");
		List<String> tags = getRangeValues(docShare, "TAG");
		List<String> rangeIds = new ArrayList<>();
		SubListUtils.dealForSubList(candidateIds, 1000, subList -> rangeIds.addAll(
				extApiDefinitionMapper.getIdsByShareParamAndIds(docShare, moduleIds, tags, subList)));
		return rangeIds;
	}

	/**
	 * 获取分享范围匹配值
	 * @param docShare 分享信息
	 * @param apiRange 接口范围
	 * @return 范围匹配值
	 */
	private List<String> getRangeValues(ApiDocShare docShare, String apiRange) {
		if (!Strings.CS.equals(docShare.getApiRange(), apiRange) || StringUtils.isBlank(docShare.getRangeMatchVal())) {
			return Collections.emptyList();
		}
		return Arrays.stream(StringUtils.split(docShare.getRangeMatchVal(), ","))
				.map(StringUtils::trim)
				.filter(StringUtils::isNotBlank)
				.toList();
	}

	/**
	 * 构建模块树查询参数
	 * @param request 查询参数
	 * @param docShare 分享对象
	 * @return 模块树查询参数
	 */
	public ApiDocShareModuleRequest buildModuleParam(ApiDocShareModuleRequest request, ApiDocShare docShare) {
		// 设置接口范围查询条件
		if (!Strings.CS.equals(docShare.getApiRange(), RANGE_ALL) && !StringUtils.isBlank(docShare.getRangeMatchVal())) {
			CombineSearch combineSearch = new CombineSearch();
			switch (docShare.getApiRange()) {
				case "MODULE" -> {
					String[] moduleIds = StringUtils.split(docShare.getRangeMatchVal(), ",");
					CombineCondition condition = buildModuleCondition("moduleId", Arrays.asList(moduleIds), "IN");
					combineSearch.setConditions(List.of(condition));
				}
				case "PATH" -> {
					if (Strings.CS.equals(docShare.getRangeMatchSymbol(), MsAssertionCondition.EQUALS.name())) {
						CombineCondition condition = buildModuleCondition("path", docShare.getRangeMatchVal(), MsAssertionCondition.EQUALS.name());
						combineSearch.setConditions(List.of(condition));
					} else {
						CombineCondition condition = buildModuleCondition("path", docShare.getRangeMatchVal(), MsAssertionCondition.CONTAINS.name());
						combineSearch.setConditions(List.of(condition));
					}
				}
				case "TAG" -> {
					// 暂时只有包含操作
					String[] tags = StringUtils.split(docShare.getRangeMatchVal(), ",");
					CombineCondition condition = buildModuleCondition("tags", Arrays.asList(tags), MsAssertionCondition.CONTAINS.name());
					combineSearch.setConditions(List.of(condition));
				}
				default -> {
				}
			}
			request.setCombineSearch(combineSearch);
		}
		return request;
	}

	/**
	 * 是否存在
	 * @param id 分享ID
	 */
	private ApiDocShare checkExit(String id) {
		ApiDocShare docShare = apiDocShareMapper.selectByPrimaryKey(id);
		if (docShare == null) {
			throw new MSException(Translator.get("api_doc_share.not_exist"));
		}
		return docShare;
	}

	private ApiDocShare checkSharePermission(String id, String password) {
		ApiDocShare docShare = checkExit(id);
		if (isInvalid(docShare)) {
			throw new MSException(Translator.get("api_doc_share.invalid"));
		}
		if (StringUtils.isNotBlank(docShare.getPassword()) && !Strings.CS.equals(docShare.getPassword(), password)) {
			throw new MSException(Translator.get("user.password.error"));
		}
		return docShare;
	}

	/**
	 * 分享是否已超出有效期
	 * @param docShare 分享信息
	 * @return 是否已失效
	 */
	private boolean isInvalid(ApiDocShare docShare) {
		Long expireTime = docShare.getInvalidTime();
		if (expireTime == null) {
			return false;
		}
		long invalidTime = expireTime;
		// 0 与 Long.MAX_VALUE 均表示永久有效
		if (invalidTime <= 0 || invalidTime == Long.MAX_VALUE) {
			return false;
		}
		return invalidTime < System.currentTimeMillis();
	}

	/**
	 * 检查分享名称是否重名
	 * @param request 请求参数
	 */
	private void checkDuplicateName(ApiDocShareEditRequest request) {
		ApiDocShareExample example = new ApiDocShareExample();
		ApiDocShareExample.Criteria criteria = example.createCriteria();
		criteria.andNameEqualTo(request.getName());
		criteria.andProjectIdEqualTo(request.getProjectId());
		if (StringUtils.isNotBlank(request.getId())) {
			criteria.andIdNotEqualTo(request.getId());
		}
		if (apiDocShareMapper.countByExample(example) > 0) {
			throw new MSException(Translator.get("api_doc_share.name_duplicate"));
		}
	}

	/**
	 * 组合左侧模块树的查询条件
	 * @param name 条件字段名
	 * @param val 条件字段值
	 * @param operator 操作符
	 * @return 组合查询条件
	 */
	private CombineCondition buildModuleCondition(String name, Object val, String operator) {
		CombineCondition condition = new CombineCondition();
		condition.setCustomField(false);
		condition.setCustomFieldType(StringUtils.EMPTY);
		condition.setName(name);
		condition.setValue(val);
		condition.setOperator(operator);
		return condition;
	}
}
