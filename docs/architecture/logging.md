# 后端日志文件说明

LingForge AI 后端使用 `logback-spring.xml` 统一配置控制台日志、全量文件日志和错误文件日志。日志配置的目标是让 AI 工作流、代码生成、Vue 构建、接口异常和运行环境问题都能被追溯，而不是只停留在前端 SSE 展示里。

## 文件位置

默认日志目录为项目根目录下的 `logs/`：

```text
logs/
├── lingforge-ai-backend.log
├── lingforge-ai-backend-error.log
└── archive/
```

其中：

- `lingforge-ai-backend.log`：全量运行日志，默认记录 `INFO` 及以上级别。
- `lingforge-ai-backend-error.log`：错误日志，只记录 `ERROR` 及以上级别。
- `logs/archive/`：滚动归档目录，历史日志会按日期和序号压缩成 `.gz` 文件。

`logs/` 是运行时产物，已加入 `.gitignore`，不会提交到仓库。

## 路径覆盖

默认日志路径适合本地开发。如果部署时希望写入指定目录，可以通过环境变量覆盖：

```bash
export LOG_HOME=/var/log/lingforge-ai
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

也可以在容器或进程管理器中设置同名环境变量。配置文件会读取：

```xml
<property name="LOG_HOME" value="${LOG_HOME:-logs}"/>
```

## 日志格式

文件日志格式：

```text
yyyy-MM-dd HH:mm:ss.SSS [thread] LEVEL logger - message
```

示例：

```text
2026-05-27 15:52:11.392 [main] INFO  i.g.s.l.w.CodeGenWorkflowFactory - 统一聊天 Graph 工作流编译完成
```

字段含义：

- 时间：精确到毫秒，便于和前端请求时间、SSE 事件时间对齐。
- 线程：区分主线程、Tomcat 请求线程、Redisson 线程、虚拟线程等。
- 级别：`INFO`、`WARN`、`ERROR` 等。
- logger：输出日志的 Java 类，默认缩短到 36 个字符。
- message：业务日志内容或异常堆栈。

控制台日志额外保留颜色高亮，文件日志不包含颜色转义字符，便于 `grep`、归档和日志平台采集。

## 滚动策略

全量日志：

- 当前文件：`logs/lingforge-ai-backend.log`
- 归档格式：`logs/archive/lingforge-ai-backend.%d{yyyy-MM-dd}.%i.log.gz`
- 单文件大小：`50MB`
- 保留时间：`30` 天
- 总大小上限：`2GB`

错误日志：

- 当前文件：`logs/lingforge-ai-backend-error.log`
- 归档格式：`logs/archive/lingforge-ai-backend-error.%d{yyyy-MM-dd}.%i.log.gz`
- 单文件大小：`20MB`
- 保留时间：`60` 天
- 总大小上限：`1GB`

这样可以避免本地或服务器磁盘被日志无限占满，同时保留足够长的错误排查窗口。

## 常见排查命令

查看实时日志：

```bash
tail -f logs/lingforge-ai-backend.log
```

只看错误：

```bash
tail -f logs/lingforge-ai-backend-error.log
```

搜索某个应用的生成过程：

```bash
rg "417145936566022144|Graph 工作流|构建项目|npm run build" logs/lingforge-ai-backend.log
```

搜索 Vue 构建失败原因：

```bash
rg "npm run build|构建失败|vite|v-else|error during build" logs/lingforge-ai-backend.log
```

搜索某次 Graph 工作流：

```bash
rg "runId=|Graph 工作流启动|Graph 节点完成|Graph 工作流完成" logs/lingforge-ai-backend.log
```

## 与工作流事件的关系

日志文件和前端 SSE 事件不是同一种东西：

- SSE 事件用于给用户展示当前生成进度，例如步骤、文件变更、构建结果。
- 日志文件用于工程排查，保留更完整的后端上下文、异常堆栈、执行目录和命令输出。

以 Vue 构建失败为例：

1. `VueProjectBuilder` 执行 `npm install` 和 `npm run build`。
2. 命令失败时，后端日志会记录退出码和构建输出。
3. `VueProjectBuildNode` 会把失败内容写入 Graph state 的 `BUILD_ERROR_MESSAGE`。
4. 前端通过 SSE 看到构建失败步骤。
5. `ReactAgentCodeGenerateNode` 在回修时读取上次构建错误，要求 AI 优先修复语法、导入、路径或类型问题。
6. 聊天历史会保存生成过程摘要，用于页面回显和后续追溯。

因此，排查问题时建议优先看：

```text
前端生成报告 → chat_history 生成摘要 → logs/lingforge-ai-backend.log → logs/lingforge-ai-backend-error.log
```

## 当前降噪配置

Spring AI Alibaba Graph 的内部节点执行器日志较密集，当前默认降低到 `WARN`：

```xml
<logger name="com.alibaba.cloud.ai.graph.executor.NodeExecutor" level="WARN"/>
```

业务节点自身日志仍保持 `INFO`，例如：

- `CodeGenWorkflowRunner`
- `VueProjectBuildNode`
- `ReactAgentCodeGenerateNode`
- `VueProjectBuilder`
- `AppServiceImpl`

如果需要临时排查 Graph 内部执行细节，可以把该 logger 调整为 `INFO` 或 `DEBUG`，排查结束后再恢复，避免日志过多影响阅读。

## 注意事项

- 不要把 `logs/` 目录提交到 Git。
- 不要在日志中主动打印 API Key、Cookie、Session、云厂商密钥等敏感信息。
- 如果某次生成涉及用户隐私或生产数据，导出日志前需要先脱敏。
- 部署环境建议将 `LOG_HOME` 指向持久化目录，并配合服务器或容器平台的日志采集策略。
