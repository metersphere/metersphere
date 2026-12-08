package io.metersphere.system.service;

import io.metersphere.sdk.constants.UserRoleScope;
import io.metersphere.sdk.constants.UserRoleType;
import io.metersphere.sdk.exception.MSException;
import io.metersphere.sdk.util.CommonBeanFactory;
import io.metersphere.sdk.util.Translator;
import io.metersphere.system.config.PermissionCache;
import io.metersphere.system.config.PermissionConfig;
import io.metersphere.system.domain.UserRole;
import io.metersphere.system.domain.UserRolePermission;
import io.metersphere.system.domain.UserRolePermissionExample;
import io.metersphere.system.dto.permission.Permission;
import io.metersphere.system.dto.permission.PermissionDefinitionItem;
import io.metersphere.system.dto.sdk.request.PermissionSettingUpdateRequest;
import io.metersphere.system.dto.sdk.request.PermissionSettingUpdateRequest.PermissionUpdateRequest;
import io.metersphere.system.mapper.UserRoleMapper;
import io.metersphere.system.mapper.UserRolePermissionMapper;
import io.metersphere.system.uid.IDGenerator;
import io.metersphere.system.uid.impl.DefaultUidGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.context.MessageSource;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static io.metersphere.sdk.constants.PermissionConstants.ORGANIZATION_TASK_CENTER_READ;
import static io.metersphere.sdk.constants.PermissionConstants.ORGANIZATION_TASK_CENTER_READ_STOP;
import static io.metersphere.sdk.constants.PermissionConstants.PROJECT_BASE_INFO_READ;
import static io.metersphere.sdk.constants.PermissionConstants.SYSTEM_SERVICE_INTEGRATION_READ;
import static io.metersphere.sdk.constants.PermissionConstants.SYSTEM_USER_READ;
import static io.metersphere.system.controller.handler.result.MsHttpResultCode.VALIDATE_FAILED;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BaseUserRolePermissionServiceTests {
    static final String ORGANIZATION_EXTENSION = "FIXTURE_EXTENSION:READ";
    private static final String ROLE_ID = "sample-role";
    private static final String PROJECT_PERMISSION = "FIXTURE:READ";
    private static final long PERMISSION_ID = 123456L;

    private final BaseUserRolePermissionService service = new BaseUserRolePermissionService();
    private final UserRoleMapper roles = mock(UserRoleMapper.class);
    private final UserRolePermissionMapper permissions = mock(UserRolePermissionMapper.class);
    private final DefaultUidGenerator uidGenerator = mock(DefaultUidGenerator.class);
    private PermissionCache cache;
    private MessageSource previousMessages;

    @BeforeEach
    void setUp() throws Exception {
        previousMessages = (MessageSource) ReflectionTestUtils.getField(Translator.class, "messageSource");
        new Translator().setMessageSource(new StaticMessageSource());
        cache = new PermissionConfig().permissionCache();
        registerPermission(cache, UserRoleType.PROJECT, PROJECT_PERMISSION);
        registerPermission(cache, UserRoleType.ORGANIZATION, ORGANIZATION_EXTENSION);
        configurePermissionService(service);
    }

    static void registerPermission(PermissionCache cache, UserRoleType type, String id) {
        Permission permission = new Permission();
        permission.setId(id);
        permission.setName(id);
        PermissionDefinitionItem child = new PermissionDefinitionItem();
        child.setName("fixture.permission.group");
        child.setPermissions(List.of(permission));
        PermissionDefinitionItem root = new PermissionDefinitionItem();
        root.setName("fixture.permission.root");
        root.setType(type.name());
        root.setOrder(Integer.MAX_VALUE);
        root.setChildren(List.of(child));
        List<PermissionDefinitionItem> definitions = new ArrayList<>(cache.getPermissionDefinition());
        definitions.add(root);
        cache.setPermissionDefinition(definitions);
    }

    private void configurePermissionService(Object service) {
        ReflectionTestUtils.setField(service, "permissionCache", cache);
        ReflectionTestUtils.setField(service, "userRoleMapper", roles);
        ReflectionTestUtils.setField(service, "userRolePermissionMapper", permissions);
    }

    @AfterEach
    void tearDown() {
        new Translator().setMessageSource(previousMessages);
    }

    @ParameterizedTest
    @ValueSource(strings = {SYSTEM_USER_READ, PROJECT_PERMISSION, PROJECT_BASE_INFO_READ, "ORGANIZATION_FIXTURE:READ",
            ORGANIZATION_TASK_CENTER_READ, ORGANIZATION_TASK_CENTER_READ_STOP})
    void validatesAllEnabledPermissionsBeforeReplacingOrganizationSettings(String invalidId) {
        role(UserRoleType.ORGANIZATION).setScopeId("sample-organization");

        MSException failure = assertThrows(MSException.class, () -> save(OrganizationUserRoleService.class, request(
                new PermissionUpdateRequest(ORGANIZATION_EXTENSION, true), new PermissionUpdateRequest(invalidId, true))));

        assertSame(VALIDATE_FAILED, failure.getErrorCode());
        verifyNoInteractions(permissions, uidGenerator);
    }

    @Test
    void leavesSettingsUntouchedIfTheRoleDoesNotExist() {
        assertThrows(MSException.class, () -> service.updatePermissionSetting(request()));
        verifyNoInteractions(permissions);
    }

    @Test
    void appliesTheOrganizationValidationToGlobalTemplates() {
        role(UserRoleType.ORGANIZATION).setScopeId(UserRoleScope.GLOBAL);

        MSException failure = assertThrows(MSException.class, () -> save(GlobalUserRoleService.class, request(
                new PermissionUpdateRequest(ORGANIZATION_EXTENSION, true), new PermissionUpdateRequest(SYSTEM_USER_READ, true))));
        assertSame(VALIDATE_FAILED, failure.getErrorCode());
        verifyNoInteractions(permissions, uidGenerator);
    }

    @ParameterizedTest
    @ValueSource(strings = {"sample-organization", UserRoleScope.GLOBAL})
    void savesRegisteredOrganizationPermissionsThroughBothRoleServices(String scopeId) throws Exception {
        role(UserRoleType.ORGANIZATION).setScopeId(scopeId);
        Class<?> entry = UserRoleScope.GLOBAL.equals(scopeId) ? GlobalUserRoleService.class : OrganizationUserRoleService.class;

        save(entry, request(new PermissionUpdateRequest(ORGANIZATION_EXTENSION, true),
                new PermissionUpdateRequest(SYSTEM_SERVICE_INTEGRATION_READ, false)));

        assertReplacementAndInsert(ORGANIZATION_EXTENSION);
    }

    @ParameterizedTest
    @EnumSource(value = UserRoleType.class, names = {"SYSTEM", "PROJECT"})
    void leavesOtherRoleTypesOnTheirOriginalWritePath(UserRoleType type) throws Exception {
        role(type);
        String existingGrant = "FIXTURE_UNLISTED:READ";

        save(BaseUserRolePermissionService.class, request(new PermissionUpdateRequest(existingGrant, true),
                new PermissionUpdateRequest(PROJECT_BASE_INFO_READ, false)));

        assertReplacementAndInsert(existingGrant);
    }

    @Test
    void clearsOrganizationSettingsWithAnEmptySelection() {
        role(UserRoleType.ORGANIZATION);
        service.updatePermissionSetting(request());
        assertReplacementCriteria();
    }

    @Test
    void acceptsUncheckedPermissionsWithoutInsertingThem() {
        role(UserRoleType.ORGANIZATION);
        service.updatePermissionSetting(request(new PermissionUpdateRequest(SYSTEM_SERVICE_INTEGRATION_READ, false),
                new PermissionUpdateRequest(ORGANIZATION_TASK_CENTER_READ, false)));
        assertReplacementCriteria();
    }

    @Test
    void readsOnlyOrganizationPermissionDefinitionsAndTheirSelection() {
        UserRole organizationRole = role(UserRoleType.ORGANIZATION);
        organizationRole.setScopeId("sample-organization");
        List<UserRolePermission> storedPermissions = List.of(SYSTEM_SERVICE_INTEGRATION_READ, ORGANIZATION_EXTENSION,
                ORGANIZATION_TASK_CENTER_READ, ORGANIZATION_TASK_CENTER_READ_STOP).stream().map(id -> {
            UserRolePermission permission = new UserRolePermission();
            permission.setPermissionId(id);
            return permission;
        }).toList();
        when(permissions.selectByExample(any(UserRolePermissionExample.class))).thenReturn(storedPermissions);
        OrganizationUserRoleService roleService = new OrganizationUserRoleService();
        ReflectionTestUtils.setField(roleService, "userRoleMapper", roles);
        ReflectionTestUtils.setField(roleService, "permissionCache", cache);
        ReflectionTestUtils.setField(roleService, "baseUserRolePermissionService", service);

        List<PermissionDefinitionItem> settings = roleService.getPermissionSetting(ROLE_ID);

        assertFalse(settings.isEmpty());
        assertTrue(settings.stream().allMatch(item -> organizationRole.getType().equals(item.getType())));
        assertEquals(List.of(SYSTEM_SERVICE_INTEGRATION_READ, ORGANIZATION_EXTENSION), settings.stream().flatMap(root -> root.getChildren().stream())
                .filter(child -> child.getPermissions() != null).flatMap(child -> child.getPermissions().stream())
                .filter(Permission::getEnable).map(Permission::getId).toList());
        assertEquals(storedPermissions, service.getByRoleId(ROLE_ID));
    }

    private UserRole role(UserRoleType type) {
        UserRole role = new UserRole();
        role.setId(ROLE_ID);
        role.setType(type.name());
        when(roles.selectByPrimaryKey(ROLE_ID)).thenReturn(role);
        return role;
    }

    private static PermissionSettingUpdateRequest request(PermissionUpdateRequest... items) {
        PermissionSettingUpdateRequest request = new PermissionSettingUpdateRequest();
        request.setUserRoleId(ROLE_ID);
        request.setPermissions(List.of(items));
        return request;
    }

    private void save(Class<?> entry, PermissionSettingUpdateRequest request) throws Exception {
        when(uidGenerator.getUID()).thenReturn(PERMISSION_ID);
        try (var loader = new RoleWriteClassLoader(); var beans = mockStatic(CommonBeanFactory.class, CALLS_REAL_METHODS)) {
            beans.when(() -> CommonBeanFactory.getBean(DefaultUidGenerator.class)).thenReturn(uidGenerator);
            Object writer = loader.loadClass(BaseUserRolePermissionService.class.getName()).getConstructor().newInstance();
            configurePermissionService(writer);
            Object target = writer;
            if (entry != BaseUserRolePermissionService.class) {
                target = loader.loadClass(entry.getName()).getConstructor().newInstance();
                ReflectionTestUtils.setField(target, "userRoleMapper", roles);
                ReflectionTestUtils.setField(target, target.getClass().getSuperclass(), "userRoleMapper", roles, null);
                ReflectionTestUtils.setField(target, "baseUserRolePermissionService", writer);
            }
            ReflectionTestUtils.invokeMethod(target, "updatePermissionSetting", request);
        }
    }

    private void assertReplacementAndInsert(String permissionId) {
        ArgumentCaptor<UserRolePermissionExample> removed = ArgumentCaptor.forClass(UserRolePermissionExample.class);
        ArgumentCaptor<UserRolePermission> inserted = ArgumentCaptor.forClass(UserRolePermission.class);
        InOrder calls = inOrder(permissions, uidGenerator);
        calls.verify(permissions).deleteByExample(removed.capture());
        calls.verify(uidGenerator).getUID();
        calls.verify(permissions).insert(inserted.capture());
        verifyNoMoreInteractions(permissions, uidGenerator);
        assertReplacementCriteria(removed.getValue());
        assertEquals(ROLE_ID, inserted.getValue().getRoleId());
        assertEquals(permissionId, inserted.getValue().getPermissionId());
        assertEquals(Long.toString(PERMISSION_ID), inserted.getValue().getId());
    }

    private void assertReplacementCriteria() {
        ArgumentCaptor<UserRolePermissionExample> removed = ArgumentCaptor.forClass(UserRolePermissionExample.class);
        verify(permissions).deleteByExample(removed.capture());
        assertReplacementCriteria(removed.getValue());
        verifyNoMoreInteractions(permissions);
    }

    private void assertReplacementCriteria(UserRolePermissionExample example) {
        assertEquals(Map.of("role_id =", ROLE_ID, "permission_id <>", PROJECT_BASE_INFO_READ),
                example.getOredCriteria().getFirst().getAllCriteria().stream().collect(Collectors.toMap(
                        UserRolePermissionExample.Criterion::getCondition, UserRolePermissionExample.Criterion::getValue)));
    }

    private static final class RoleWriteClassLoader extends URLClassLoader {
        private static final Set<String> ISOLATED_CLASSES = Set.of(IDGenerator.class.getName(),
                BaseUserRolePermissionService.class.getName(), BaseUserRoleService.class.getName(),
                GlobalUserRoleService.class.getName(), OrganizationUserRoleService.class.getName());

        private RoleWriteClassLoader() {
            super(new URL[]{IDGenerator.class.getProtectionDomain().getCodeSource().getLocation()}, IDGenerator.class.getClassLoader());
        }

        @Override
        protected synchronized Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (!ISOLATED_CLASSES.contains(name)) {
                return super.loadClass(name, resolve);
            }
            // 隔离 IDGenerator 首次初始化保存的 Bean，DTO 与 Mapper 继续使用父加载器。
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) {
                loaded = findClass(name);
            }
            if (resolve) {
                resolveClass(loaded);
            }
            return loaded;
        }
    }
}
