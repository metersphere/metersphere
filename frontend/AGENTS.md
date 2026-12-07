# Repository Guidelines

本文件适用于 `frontend/`。通用约定见[仓库根指南](../AGENTS.md)。以下 pnpm 命令均在 `frontend/` 下运行。

## 本地开发

- Maven 前端构建使用 Node.js 20.8.1 和 pnpm 8.4.0。
- 执行 `pnpm install` 和 `pnpm dev` 启动 Vite。联调时可在 `.env.development.local` 中设置 `VITE_DEV_DOMAIN`，指向可用的后端。代理规则见 `config/vite.config.dev.ts`。

## 页面、请求与翻译

- 将页面放到 `src/views` 下对应的业务目录。跨页面共享组件放在 `src/components`，共享状态放在 `src/store/modules`，并沿用现有 Pinia 模块的写法。
- 在 `src/api/requrls` 维护接口路径，在 `src/api/modules` 实现请求方法，并复用 `src/api/http` 的请求封装。修改接口时同步核对请求参数和响应类型。
- 新增界面文案时，同时更新 `src/locale` 中对应的 `zh-CN` 和 `en-US` 翻译。已有页面级翻译目录时，沿用该目录的组织方式。
- 随应用打包的资源放在 `src/assets`，由 Vite 原样提供的静态文件放在 `public`。

## 代码风格

Vue 和 TypeScript 遵循 Prettier 配置，使用 2 空格缩进和单引号。`pnpm lint` 和 `pnpm lint:styles` 分别运行 ESLint 和 Stylelint，两条命令都会自动修复文件。

## 提交前验证

- 运行 `pnpm type:check`。提交钩子还会对暂存文件运行 `lint-staged`。执行会自动修复文件的检查后，核对差异再提交。
- 在 Vite 中验证改动涉及的页面和交互。涉及 API 联调时，检查受影响的请求和错误提示。涉及构建配置或资源路径时，运行 `pnpm build`。
