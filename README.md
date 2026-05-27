# LingForge AI

LingForge AI 是一个面向 AI 应用生成的开源工作台。用户用自然语言描述需求，系统会自动完成需求理解、方案规划、代码生成、构建检查、可视化修改、预览部署和源码下载，适合用来探索 AI Agent、AI 工作流和零代码应用生成平台的工程化实现。

## 界面预览

### 首页工作台

![img.png](docs/images/应用首页.png)

### 登录页

![img.png](docs/images/登录页.png)

### 应用生成中
![img.png](docs/images/应用生成中.png)

### 代码预览
![img.png](docs/images/代码预览.png)

### 项目预览
![img.png](docs/images/项目预览.png)

### 可视化修改
![img.png](docs/images/可视化修改.png)
![img.png](docs/images/可视化修改结果.png)

### 连续性对话
![img.png](docs/images/对话记忆.png)
![img.png](docs/images/对话记忆2.png)
![img.png](docs/images/基础对话.png)![img.png](docs/images/基础对话.png)

## 核心能力

- **自然语言生成应用**：根据用户需求自动选择 HTML、多文件或 Vue 工程生成模式。
- **Graph 工作流编排**：将需求分析、设计规划、代码生成、质量检查、构建回修和记忆保存拆成可观测节点。
- **Vue 工程工具调用**：AI 可通过读写文件、目录读取、局部修改和行范围读取等工具增量维护项目。
- **可视化修改定位**：预览构建产物通过 `data-loc` 标记源码位置，选中页面元素后优先按源码坐标修改。
- **流式交互体验**：后端使用 SSE 持续推送生成过程、工具调用结果、构建状态和错误信息。
- **应用生命周期管理**：支持应用创建、重命名、删除、预览、部署、封面截图和项目下载。
- **多层记忆与缓存**：结合 Redis 和 Caffeine 管理 AI 会话记忆与服务实例。

## AI 工作流亮点

LingForge AI 的核心不是简单调用一次大模型，而是把一次“生成 / 修改应用”的请求拆成可路由、可观测、可回修的 Graph 工作流。后端基于 Spring AI Alibaba Graph 编排节点，每个节点负责一个明确职责，并通过 SSE 将步骤、增量文本、文件变更、构建状态和错误信息实时推送到前端。

```mermaid
flowchart TD
    Start([用户消息]) --> LoadMemory[加载项目上下文]
    LoadMemory --> IntentRouter{意图识别}
    IntentRouter -->|普通对话| GeneralChat[AI 回复]
    GeneralChat --> SaveMemory[保存项目记忆]
    IntentRouter -->|生成或修改代码| Requirements[需求分析]
    Requirements --> Plan[技术方案设计]
    Plan --> CodeAgent[ReactAgent 代码生成]
    CodeAgent --> QualityCheck{质量检查}
    QualityCheck -->|通过，Vue 工程| Build[项目构建]
    QualityCheck -->|通过，非 Vue 工程| SaveMemory
    QualityCheck -->|未通过且可重试| CodeAgent
    Build -->|构建成功| SaveMemory
    Build -->|构建失败且可回修| CodeAgent
    Build -->|达到重试上限| SaveMemory
    SaveMemory --> End([输出结果])
```

### 工作流节点

- **load_memory：加载项目上下文**  
  从应用维度加载历史对话、项目摘要、设计决策、用户偏好和已知问题，让后续生成不是“无记忆重来”，而是在同一个应用上连续迭代。

- **intent_router：意图识别与分流**  
  根据用户输入和项目上下文判断本轮是普通问答，还是需要进入代码生成 / 修改流程。普通问答直接进入回复节点，代码任务进入需求分析链路。

- **requirements_analysis：需求分析**  
  将用户的自然语言诉求整理成结构化需求，结合项目历史信息识别页面目标、功能范围、交互行为和约束条件，减少后续代码生成时的歧义。

- **plan_design：技术方案设计**  
  在写代码前先生成实现方案，明确页面结构、组件拆分、样式方向、数据流和需要改动的文件范围，避免 Agent 直接盲写。

- **code_generator：ReactAgent 文件级生成**  
  通过 LangChain4j ReactAgent 调用项目工具完成代码生成和修改。Vue 工程模式下支持读取目录、读取文件、读取指定行范围、写入文件、局部修改和删除文件，适合多轮维护已有工程。

- **code_quality_check：质量检查与回修路由**  
  对生成结果做质量评审，发现缺失文件、明显语法问题、需求遗漏或结构异常时，会把问题写回工作流状态，并路由回代码生成节点进行修复。

- **build_project：Vue 构建验证**  
  Vue 工程会执行真实构建检查。构建失败时，工作流会把构建错误、失败阶段和错误指纹回传给代码生成节点，让 Agent 优先修复导入、路径、语法和类型问题。

- **save_memory：保存项目记忆**  
  工作流结束前会沉淀项目摘要、设计决策、用户偏好和构建问题，供下一轮生成、可视化修改或普通问答复用。

### 机制特点

- **统一聊天入口**：普通对话、首次生成、增量修改和可视化修改都复用 `/app/chat` SSE 流程，由工作流内部做意图分流。
- **状态化 Graph 执行**：`runId`、`appId`、生成类型、需求分析、技术方案、构建结果、质量结果、重试次数等都写入 Graph state，节点之间通过状态传递上下文。
- **可观测事件流**：工作流输出统一封装为 `WorkflowStreamEvent`，前端可以展示步骤进度、节点详情、AI 文本增量、文件操作、构建结果和最终完成状态。
- **失败回修闭环**：质量检查失败或 Vue 构建失败时不会立即结束，而是携带失败原因回到生成节点；同时记录失败指纹，连续相同错误达到阈值后停止无效重试。
- **面向可视化修改优化**：当用户从预览页面选中带 `data-loc` 的元素时，源码位置会进入工作流上下文，Agent 优先读取对应文件行号附近内容，再做最小范围修改。
- **会话复用与断线恢复**：生成过程由应用维度的会话服务管理，SSE 连接中断后可以复用正在运行的生成会话并回放已产生事件，避免重复启动工作流和重复写文件。

## 技术栈

后端：

- Java 21
- Spring Boot 3.5
- MyBatis Flex
- LangChain4j
- Spring AI Alibaba Graph
- WebFlux SSE
- MySQL
- Redis
- 腾讯云 COS

前端：

- Vue 3
- Vite
- TypeScript
- Pinia
- Vue Router
- Ant Design Vue
- CodeMirror

## 项目结构

```text
.
├── src/main/java/io/github/sceneryj/lingforgeai
│   ├── ai                 # AI 服务、工具调用、记忆工厂
│   ├── controller         # REST / SSE 接口
│   ├── core               # 代码生成、解析、保存、构建核心逻辑
│   ├── model              # 实体、DTO、VO、枚举
│   ├── service            # 业务服务
│   └── workflow           # Graph 工作流节点与路由
├── src/main/resources
│   ├── prompt             # 系统提示词
│   └── application.yml    # 应用配置
├── lingforge-ai-frontend  # Vue 前端
├── docs                   # 架构与需求变更文档
├── sql                    # 数据库初始化脚本
└── tmp                    # 本地生成代码、部署产物等临时目录
```

## 快速开始

### 1. 准备依赖

需要安装：

- JDK 21+
- Maven 3.9+
- Node.js 20+
- MySQL 8+
- Redis 6+

### 2. 初始化数据库

默认数据库名为 `lingforge_ai`，可直接执行：

```bash
mysql -uroot -proot < sql/create_table.sql
```

默认本地配置：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/lingforge_ai
    username: root
    password: root
  data:
    redis:
      host: localhost
      port: 6379
```

### 3. 配置 AI Key

后端默认读取环境变量：

```bash
export AI_DEEPSEEK_API_KEY=your-api-key
export AI_DEEPSEEK_BASE_URL=https://api.deepseek.com
export AI_DEEPSEEK_MODEL=deepseek-chat
```

也可以在本地自行创建未纳入 Git 的配置文件覆盖敏感配置。

### 4. 启动后端

```bash
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

后端默认地址：

```text
http://localhost:8123/api
```

### 5. 启动前端

```bash
cd lingforge-ai-frontend
npm install
npm run dev
```

前端默认地址：

```text
http://localhost:5173
```

### 6. 查看日志

后端默认将运行日志写入：

```text
logs/lingforge-ai-backend.log
logs/lingforge-ai-backend-error.log
```

日志目录可通过 `LOG_HOME` 环境变量覆盖。更多说明见：[后端日志文件说明](docs/architecture/logging.md)。

## 常用命令

后端：

```bash
sh ./mvnw clean compile -DskipTests
sh ./mvnw test
sh ./mvnw test -Dtest=VueProjectBuilderTest
```

前端：

```bash
cd lingforge-ai-frontend
npm run build
npm run lint
npm run format
```

## 可视化修改机制

LingForge AI 的 Vue 预览构建会在构建产物中注入源码定位信息：

```html
<h1 data-loc="src/pages/Home.vue:75">Hello</h1>
```

这个属性只存在于预览构建产物中，不会写回用户源码，也不会出现在部署构建产物中。选中元素后，前端会把 `data-loc` 发送给后端，后端优先读取对应文件和行号附近源码，再执行最小范围修改。

更多细节见：[可视化修改 data-loc 机制需求变更文档](docs/architecture/visual-edit-data-loc-change.md)。

## 开源前安全说明

本仓库不应提交真实密钥、云厂商凭证、数据库密码或生产环境配置。请通过环境变量或本地忽略文件管理敏感信息。

已在 `.gitignore` 中忽略：

- `application-local.yml`
- `tmp/`
- `target/`
- IDE 与构建产物

## 许可证

本项目基于 [MIT License](LICENSE) 开源。
