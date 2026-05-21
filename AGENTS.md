# AGENTS.md

This file provides guidance to Codex (Codex.ai/code) when working with code in this repository.

## 工作原则

- 解决问题必须从根本机制和源头入手，先确认真实根因，再做机制层修复；不得为了展示效果做前端伪装、延时模拟、假流式、假状态或其他虚假适配。如果暂时只能做权宜方案，必须明确说明它不是根治，并先征得用户同意。

## 常用命令

```bash
# 后端
./mvnw spring-boot:run                                      # 启动后端（端口 8123）
./mvnw spring-boot:run -Dspring-boot.run.profiles=local     # 指定 profile 启动
./mvnw clean compile -DskipTests                             # 编译（跳过测试）
./mvnw test                                                  # 运行所有测试
./mvnw test -Dtest=ClassName                                # 运行单个测试类

# 前端（目录: yu-ai-code-mother-frontend）
npm run dev        # 启动前端开发服务器（Vite，代理 /api 到 localhost:8123）
npm run build      # 类型检查 + 构建
npm run lint       # ESLint 检查并修复
npm run format     # Prettier 格式化
npm run openapi2ts # 从 OpenAPI 生成 TypeScript 类型
```

## 技术栈

- **后端**: Spring Boot 3.5.4, Java 21, MyBatis Flex, LangChain4j 1.1.0
- **前端**: Vue 3 + Vite + Ant Design Vue 4 + Pinia + Vue Router
- **数据库**: MySQL, Redis（Session + AI 对话记忆持久化）
- **存储**: 腾讯云 COS
- **API 文档**: Knife4j (springdoc-openapi)
- **AI 数据流**: WebFlux SSE (Server-Sent Events) 流式响应

## 项目架构

本项目是一个 **AI 零代码应用生成平台**，用户输入需求描述，AI 自动生成可运行的 Web 应用，支持可视化编辑、一键部署和项目下载。

### 三种代码生成模式（CodeGenTypeEnum）

| 模式 | 枚举值 | 说明 |
|------|--------|------|
| 原生 HTML | `html` | AI 流式生成单文件 HTML，直接渲染到前端预览 |
| 多文件 | `multi_file` | AI 流式生成多文件项目（HTML/CSS/JS），前端展示文件列表 |
| Vue 工程 | `vue_project` | AI 通过**工具调用**生成完整 Vue + Vite 项目，支持增量修改 |

### 后端分层

```
controller/     - REST 控制器（AppController 核心入口）
service/        - 业务服务层（AppServiceImpl 编排整体流程）
core/           - 核心逻辑门面（AiCodeGeneratorFacade + 代码解析/保存/流式处理）
ai/             - AI 服务层（LangChain4j 接口 + 工厂 + 路由 + 工具）
model/          - 数据模型（entity/dto/vo/enums）
mapper/         - MyBatis Flex Mapper
config/         - Spring 配置（CORS, Redis 记忆存储, 推理模型）
manager/        - 外部服务管理器（CosManager）
annotation/aop/ - 权限校验（@AuthCheck + AuthInterceptor）
constant/       - 常量定义（AppConstant, UserConstant）
```

### 核心请求流程（用户创建应用并生成代码）

```
1. POST /api/app/add   → AppServiceImpl.createApp()
   → AiCodeGenTypeRoutingService.routeCodeGenType()  # AI 智能选择生成模式
   → 保存 App 实体

2. GET /api/app/chat/gen/code?appId=&message=  (SSE)
   → AppServiceImpl.chatToGenCode()
   → AiCodeGeneratorFacade.generateAndSaveCodeStream()
   → StreamHandlerExecutor 处理流并持久化对话历史
```

### AiCodeGeneratorServiceFactory（AI 服务工厂）

- 每个 appId 创建独立的 `AiCodeGeneratorService` 实例（LangChain4j 的 `AiServices`）
- 使用 **Caffeine 本地缓存**（最大 1000 实例，30 分钟过期）
- Vue 工程模式使用 `reasoningStreamingChatModel` + 工具调用（读写文件）
- HTML/多文件模式使用 `openAiStreamingChatModel` + 纯流式输出
- 每个实例有独立的 `MessageWindowChatMemory`，对话记忆通过 Redis 持久化

### AI 工具集（仅 Vue 工程模式使用）

`ai/tools/` 目录下实现了 LangChain4j `@Tool` 注解的文件操作工具：
- **FileWriteTool** - 写入文件
- **FileModifyTool** - 增量修改文件（oldContent → newContent）
- **FileReadTool** - 读取文件内容
- **FileDeleteTool** - 删除文件
- **FileDirReadTool** - 读取目录结构

所有工具继承 `BaseTool` 抽象类，由 `ToolManager` 统一管理注册。

### 代码解析与保存（策略模式）

- **CodeParserExecutor** → 根据模式选择 HtmlCodeParser / MultiFileCodeParser 解析 AI 输出
- **CodeFileSaverExecutor** → 根据模式选择对应的 Saver 保存文件到磁盘
- 保存路径: `CODE_OUTPUT_ROOT_DIR/{type}_{appId}/`

### 应用部署流程

1. 检查代码目录是否存在
2. Vue 工程需要先 `npm install && npm run build`（VueProjectBuilder）
3. 复制文件到部署目录，生成 6 位 deployKey
4. 异步使用 Selenium 截图（ScreenshotService → WebScreenshotUtils）作为封面
5. 返回可访问 URL

### System Prompt 管理

AI 提示词存放在 `src/main/resources/prompt/` 目录，通过 `@SystemMessage(fromResource = "...")` 注入：
- `codegen-html-system-prompt.txt` - HTML 模式
- `codegen-multi-file-system-prompt.txt` - 多文件模式
- `codegen-vue-project-system-prompt.txt` - Vue 工程模式
- `codegen-routing-system-prompt.txt` - AI 路由判断模式

### 前端路由

| 路径 | 页面 | 说明 |
|------|------|------|
| `/` | HomePage | 主页（应用列表） |
| `/user/login` | UserLoginPage | 登录 |
| `/user/register` | UserRegisterPage | 注册 |
| `/app/chat/:id` | AppChatPage | 核心：AI 对话生成代码 |
| `/app/edit/:id` | AppEditPage | 可视化编辑（实时预览 + AI 修改） |
| `/admin/userManage` | UserManagePage | 管理员：用户管理 |
| `/admin/appManage` | AppManagePage | 管理员：应用管理 |
| `/admin/chatManage` | ChatManagePage | 管理员：对话管理 |

### 数据库

初始建表 SQL: `sql/create_table.sql`
MyBatis Flex 代码生成器: `generator/MyBatisCodeGenerator.java`（直接运行 main 方法）
