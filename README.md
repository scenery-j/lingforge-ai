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

## 核心能力

- **自然语言生成应用**：根据用户需求自动选择 HTML、多文件或 Vue 工程生成模式。
- **Graph 工作流编排**：将需求分析、设计规划、代码生成、质量检查、构建回修和记忆保存拆成可观测节点。
- **Vue 工程工具调用**：AI 可通过读写文件、目录读取、局部修改和行范围读取等工具增量维护项目。
- **可视化修改定位**：预览构建产物通过 `data-loc` 标记源码位置，选中页面元素后优先按源码坐标修改。
- **流式交互体验**：后端使用 SSE 持续推送生成过程、工具调用结果、构建状态和错误信息。
- **应用生命周期管理**：支持应用创建、重命名、删除、预览、部署、封面截图和项目下载。
- **多层记忆与缓存**：结合 Redis 和 Caffeine 管理 AI 会话记忆与服务实例。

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
