# Repository Guidelines

本文件适用于 `backend/`。通用约定见[仓库根指南](../AGENTS.md)。

## 模块与数据库变更

- 将接口和业务逻辑放入 `services/` 下对应的模块。修改公共领域模型或服务间接口时，先检查 `framework/domain`、`framework/provider` 和相关调用方。应用装配与启动配置位于 `app/`，本地可在 IDE 中运行 `io.metersphere.Application`。
- 在 `framework/domain/src/main/resources/migration` 中按版本添加迁移脚本。沿用同版本目录的 `ddl`、`dml` 划分和 Flyway 文件命名。已发布的迁移需要调整时，新增迁移脚本。

## 接口测试执行链路

接口测试由 MeterSphere 调度、`task-runner` 执行、`result-hub` 处理结果。修改任务下发、脚本与资源读取、报告回传或队列续跑时，参阅[接口测试执行链路](services/api-test/api-test-execution.md)。

## 构建与测试

- 在仓库根目录运行 `./mvnw -pl '!frontend' test` 执行全部后端测试。仅安装后端模块时，参阅 [build.md](../build.md)。
- 在仓库根目录运行 `./mvnw -pl backend/services/test-plan -am test`，测试目标模块及其所需的上游模块。将示例路径替换为实际修改的模块。
- 在所属模块的 `src/test/java` 中编写 JUnit 5 测试，沿用相邻测试的包结构和 `*Test.java` 或 `*Tests.java` 命名。修改行为时补充回归测试。需要 Spring 上下文时，复用模块已有的测试注解或基类，例如 `@BugManagementTest`。对异步结果使用 Awaitility 等待可观察条件。
- 运行依赖 Testcontainers 的集成测试前启动 Docker。Maven 配置了 JaCoCo 覆盖率报告。

## Java 代码风格

使用 4 空格缩进。类名使用 PascalCase，方法名使用 lowerCamelCase。包名沿用 `io.metersphere` 下的现有结构。
