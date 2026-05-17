# Spring AI Alibaba 迁移设计

## 目标

将 AI 代码生成平台从 LangChain4j 1.1.0 迁移到 Spring AI Alibaba 1.1.2.0，所有 AI 调用基于 ReactAgent。

## 动机

- LangChain4j 的 `AiServices` 实例绑定 `ChatMemory`，无法并发，迫使每个 appId 创建独立实例（工厂模式 + Caffeine 缓存）
- 定制了 LangChain4j 源码（`dev.langchain4j` 包）来支持工具调用的流式输出，维护成本高
- ReactAgent 通过 `threadId` 原生支持多会话隔离，架构更简洁
- Spring AI Alibaba 是 Spring 生态的一等公民，配置风格和 Spring Boot 一致

## 依赖变更

### 删除
- `dev.langchain4j:langchain4j`
- `dev.langchain4j:langchain4j-open-ai-spring-boot-starter`
- `dev.langchain4j:langchain4j-reactor`
- `dev.langchain4j:langchain4j-community-redis-spring-boot-starter`

### 新增
- `com.alibaba.cloud.ai:spring-ai-alibaba-bom:1.1.2.0`（BOM）
- `com.alibaba.cloud.ai:spring-ai-alibaba-starter-dashscope`
- `org.redisson:redisson-spring-boot-starter`（RedisSaver 依赖）

### 保留
- Spring Boot 3.5.4、MyBatis Flex、Spring Session Redis、Caffeine（其他缓存场景）、COS、Knife4j、Hutool

## 架构对比

```
迁移前 (LangChain4j)                      迁移后 (Spring AI Alibaba)
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
AiCodeGeneratorService (接口+注解)    →   无接口，ReactAgent 直接调用
AiCodeGeneratorServiceFactory         →   无，单例 Bean + threadId 隔离
AiCodeGenTypeRoutingService (接口)    →   ReactAgent（路由 Agent）
Caffeine AI实例缓存                    →   删除
RedisChatMemoryStore                  →   RedisSaver (RedissonClient)
MessageWindowChatMemory               →   RunnableConfig.threadId
@SystemMessage(fromResource)          →   .systemPrompt(文件读取后设置)
@Tool / BaseTool / ToolManager        →   FunctionToolCallback
TokenStream → Flux 适配               →   ReactAgent.stream() 原生 Flux<NodeOutput>
dev.langchain4j.*                     →   删除整个包
```

## 四个 Agent Bean

均定义在 `config/AgentConfig.java`，单例 Bean。

### htmlAgent
- 无工具
- systemPrompt 从 `prompt/codegen-html-system-prompt.txt` 加载
- 用途：流式生成单文件 HTML 代码

### multiFileAgent
- 无工具
- systemPrompt 从 `prompt/codegen-multi-file-system-prompt.txt` 加载
- 用途：流式生成多文件项目代码

### vueProjectAgent
- 工具：writeFile / modifyFile / readFile / deleteFile / readDir（5 个 FunctionToolCallback）
- systemPrompt 从 `prompt/codegen-vue-project-system-prompt.txt` 加载
- 用途：通过工具调用生成完整 Vue + Vite 项目

### routingAgent（AI 智能路由）
- 无工具
- systemPrompt 从 `prompt/codegen-routing-system-prompt.txt` 加载
- 用途：根据用户需求判断应使用哪种代码生成模式（HTML / 多文件 / Vue 工程）

## 工具迁移

5 个文件操作工具从 `@Tool` 注解迁移为 `FunctionToolCallback`：

| LangChain4j | Spring AI Alibaba |
|-------------|-------------------|
| `@Tool("写入文件到指定路径")` | `FunctionToolCallback.builder().name("writeFile").description("...")` |
| `@P("文件的相对路径")` | `inputType(WriteFileInput.class)` 记录定义 |
| `@ToolMemoryId Long appId` | 通过 `ToolContext` 获取 appId（每次调用 put 到 context） |
| `BaseTool.generateToolExecutedResult()` | 移到 `JsonMessageStreamHandler` 中统一处理 |

工具类保持 Spring Bean，去除 `BaseTool` 继承和 `@Tool` 注解，改为普通方法，然后用 `FunctionToolCallback` 包装。

## 流式输出适配

HTML/多文件模式：`ReactAgent.stream()` → `Flux<NodeOutput>` → 过滤 `isSTART`/`isEND` → 提取 AI 文本 → `Flux<String>`

Vue 工程模式：`ReactAgent.stream()` → `Flux<NodeOutput>` → 按消息类型分类：
- `AssistantMessage` → `AiResponseMessage`（AI 文本）
- `ToolExecutionResultMessage` → `ToolExecutedMessage`（工具执行结果）

保持当前前端 SSE 消息格式不变，`SimpleTextStreamHandler` / `JsonMessageStreamHandler` 可复用。

## 对话记忆

- `RedisSaver` 替代 `RedisChatMemoryStore`，底层使用 `RedissonClient`
- `RunnableConfig.threadId = String.valueOf(appId)` 实现按应用隔离会话
- 删除 `chatHistoryService.loadChatHistoryToMemory()` 预热逻辑，`RedisSaver` 自动从 Redis 加载
- `ChatHistoryService` 保留：Agent 流完成后持久化到 MySQL 供前端查询

## 初始化记忆加载

当创建新会话时，从 MySQL 加载最近 20 条对话历史到 Agent 记忆：

```java
// 在调用 Agent 前，如果 Redis 中没有该 threadId 的记录
// 从 MySQL 查询历史消息，构建 Spring AI Message 列表
// 通过 agent.invoke(messages, config) 预热记忆
```

## 文件变更清单

| 操作 | 文件 |
|------|------|
| 删 | `ai/AiCodeGeneratorService.java` |
| 删 | `ai/AiCodeGeneratorServiceFactory.java` |
| 删 | `ai/AiCodeGenTypeRoutingService.java` |
| 删 | `ai/AiCodeGenTypeRoutingServiceFactory.java` |
| 删 | `ai/tools/BaseTool.java` |
| 删 | `ai/tools/ToolManager.java` |
| 删 | `ai/model/` 整个包 |
| 删 | `dev/langchain4j/` 整个包 |
| 删 | `config/ReasoningStreamingChatModelConfig.java` |
| 删 | `config/RedisChatMemoryStoreConfig.java` |
| 改 | `ai/tools/FileWriteTool.java` |
| 改 | `ai/tools/FileModifyTool.java` |
| 改 | `ai/tools/FileReadTool.java` |
| 改 | `ai/tools/FileDeleteTool.java` |
| 改 | `ai/tools/FileDirReadTool.java` |
| 改 | `core/AiCodeGeneratorFacade.java` |
| 改 | `core/handler/JsonMessageStreamHandler.java` |
| 改 | `core/handler/SimpleTextStreamHandler.java` |
| 改 | `core/handler/StreamHandlerExecutor.java` |
| 改 | `core/parser/CodeParserExecutor.java` |
| 改 | `core/saver/CodeFileSaverExecutor.java` |
| 改 | `service/impl/AppServiceImpl.java` |
| 改 | `controller/AppController.java` |
| 改 | `exception/ErrorCode.java` |
| 改 | `pom.xml` |
| 改 | `application.yml` |
| 新 | `config/AgentConfig.java` |

## 未涉及变更

以下模块不变：用户模块（UserController/UserService）、应用 CRUD、部署逻辑（AppController.deployApp）、下载逻辑（ProjectDownloadService）、截图服务（ScreenshotService）、静态资源服务（StaticResourceController）、Vue 构建器（VueProjectBuilder）、前端（Vue 3）。
