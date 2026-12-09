# Repository Guidelines

## 项目结构

- `backend/` 是 Java 和 Spring Boot 多模块项目。修改后端代码时，参阅[后端指南](backend/AGENTS.md)。
- `frontend/` 是 Vue 3 和 TypeScript 项目。修改前端代码时，参阅[前端指南](frontend/AGENTS.md)。

## 全仓构建

使用 JDK 21，在仓库根目录运行 `./mvnw clean package` 构建并打包完整应用。在 Windows PowerShell 中用 `./mvnw.cmd` 替代 `./mvnw`。

## 提交、推送与拉取请求

提交代码、推送分支或准备拉取请求时，参阅[代码提交与推送规范](.github/git-workflow.md)。
