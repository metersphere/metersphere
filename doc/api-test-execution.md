# 接口测试执行链路

MeterSphere 是主应用，负责调度测试并提供执行所需的脚本和资源。`task-runner` 用 JMeter 执行任务。`result-hub` 消费执行结果、写入报告，并在需要时通知主应用继续调度。

```text
MeterSphere ──下发任务──▶ task-runner
task-runner ──按需获取脚本和资源──▶ MeterSphere
task-runner ──API_REPORT_TOPIC──▶ result-hub
result-hub ──API_REPORT_TASK_TOPIC──▶ MeterSphere
```

## 正式执行流程

1. **主应用下发任务。** `api-test` 模块的 `ApiExecuteService` 准备执行参数，按资源池类型走节点或 Kubernetes 执行路径。执行请求包含 `TaskInfo` 和任务项 `TaskItem`。`task-runner` 的 `ApiTestController` 提供 `POST /api/run` 和 `POST /api/batch/run`。
2. **执行器获取脚本和资源。** `task-runner` 的 `ApiTestService` 按任务配置决定是否通过 `MsClient` 向 MeterSphere 拉取脚本。主应用的 `ApiExecuteResourceController` 提供 `POST /api/execute/resource/script` 和 `GET /api/execute/resource/file/{fileId}`，分别用于获取执行脚本和文件。
3. **执行器上报结果。** `JMeterApiRunner` 使用 JMeter 执行脚本。`ApiBackendListener` 将执行过程数据和结束事件封装为 `TaskResultDTO`，发送到 Kafka 的 `API_REPORT_TOPIC`。结束事件携带 `hasEnded=true`。
4. **结果服务处理报告。** `result-hub` 的 `ApiReportListener` 消费结果，`ApiReportTask` 按 `hasEnded` 分流。`TaskResultService` 按资源类型保存接口用例或场景的报告明细，并在结束时处理报告收尾。收尾返回 `ApiNoticeDTO` 时，`ApiReportTask` 将其发送到 `API_REPORT_TASK_TOPIC`。
5. **主应用处理完成通知。** MeterSphere 的 `MessageListener` 消费 `API_REPORT_TASK_TOPIC`，按配置发送通知、推进串行队列或启动下一测试集，并处理失败停止。

## 调试执行

`task-runner` 的 `ApiSampleListener` 将调试事件发往 `API_REPORT_DEBUG_TOPIC`。MeterSphere 的 `DebugListener` 消费事件，并通过 WebSocket 推送给页面。排查调试页面时，从该主题和对应的 WebSocket 连接入手。

## 跨仓修改与排查

- 主应用入口位于 `backend/services/api-test`，测试计划相关调度位于 `backend/services/test-plan`。执行器代码位于 `task-runner` 的 `io.metersphere.runner.api` 包，报告消费和处理位于 `result-hub` 的 `io.metersphere.result.api` 包。
- 任务与结果 DTO、Kafka 主题常量位于 MeterSphere 的 `backend/framework/sdk`。修改字段或消息语义时，核对三个项目的生产端和消费端。
- 报告未结束时，用 `taskId`、任务项 `id` 和 `reportId` 串联下发、执行上报和报告处理日志。串行任务未续跑时，再用 `queueId` 检查完成通知和主应用队列状态。
