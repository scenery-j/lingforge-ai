# 可视化修改 data-loc 机制需求变更文档

## 背景

当前平台支持在预览页开启可视化编辑，用户点击页面元素后，将选中元素信息发送给 AI，再由 AI 修改生成项目源码。旧方案主要依赖 DOM selector、文本内容、class 和样式摘要来推断源码位置。这种方式在简单页面可用，但在 Vue 工程模式下存在明显不确定性：

- 同一页面可能有多个相似 class、相似文案或重复组件。
- DOM 结构来自 Vue 编译产物，和 `.vue` 源码结构不完全等价。
- AI 需要“猜文件、猜行号、猜组件”，容易改错文件或扩大修改范围。
- 复杂模板、条件渲染、循环渲染、组件拆分后，selector 很难稳定映射源码。

因此本次变更将可视化修改从“选中 DOM 后让 AI 猜源码”升级为“预览构建产物携带源码位置，选中 DOM 后优先按源码坐标定位”。

## 变更目标

目标：

- 预览构建产物中的真实 DOM 元素带有源码位置，例如 `data-loc="src/pages/Home.vue:75"`。
- 用户源码文件不出现 `data-loc`，不污染 `src/**/*.vue`。
- 不引入 `data-element-id`，不生成额外元素映射清单文件。
- 前端选中元素时读取 `data-loc` 并传给后端 AI 工作流。
- 后端收到源码位置后优先按文件和行号附近代码定位，再做最小范围修改。
- 部署构建默认不携带 `data-loc`，避免暴露源码路径。
- 预览构建注入必须基于 Vue 官方编译器 AST，而不是正则或自写 HTML 扫描器。
- AI 生成流异常中断时，不能直接让工作流失败；应继续检查已生成文件并进入构建/回修链路。

非目标：

- 第一阶段不做结构化编辑面板。
- 第一阶段不新增 `/app/visual-edit` 专用接口。
- 第一阶段不做 AST 写入工具或行级 patch 工具。
- 第一阶段不做乐观预览。
- 第一阶段仅升级 Vue 工程模式；HTML 和 multi_file 仍沿用原 selector 方案。

## 核心设计

### 仅保留 data-loc

预览构建产物中的元素示例：

```html
<h1 data-loc="src/pages/Home.vue:75">Sign in or sign up</h1>
```

只使用一个定位属性：

```text
data-loc = 源码相对路径 + 1-based 起始行号
```

不使用：

- `data-element-id`
- 元素映射清单 JSON
- 源码内手写埋点

这样可以避免维护额外映射文件，也避免构建后源码行号变化导致映射文件过期。

### 预览构建时注入

Vue 工程预览构建不直接使用普通 `npm run build`，而是由后端创建临时 Vite config：

```bash
npm run build -- --config <temp-vite-config>
```

临时 config 的职责：

- 读取用户项目原始 `vite.config.js`。
- 合并一个 `enforce: 'pre'` 的预览专用 Vite 插件。
- 在 `@vitejs/plugin-vue` 编译前处理 `.vue` 文件。
- 只修改 Vite transform 内存结果，不写回磁盘。
- 构建结束后删除临时 config。

部署构建仍使用普通构建路径，不带该临时 config。

## AST 注入方案

旧的正则或手写扫描器无法覆盖 Vue template 语法。例如：

```vue
<aside class="related-news" v-if="relatedNews.length > 0">
```

如果用简单正则找 `>`，会把属性表达式里的 `>` 当成标签结束符，生成非法模板。类似风险还包括：

- 多行属性。
- `:style` 对象表达式。
- 模板字符串。
- 指令表达式里的比较符。
- 自闭合标签。
- 组件标签与普通 DOM 标签混用。

因此新方案使用官方编译器 AST：

- `@vue/compiler-sfc` 解析 `.vue` 单文件组件。
- `@vue/compiler-dom` 解析 `<template>` AST。
- `magic-string` 基于 AST offset 插入属性。

插入位置不再扫描起始标签，而是：

- 有属性时，插到最后一个属性 `loc.end.offset` 后。
- 无属性时，插到标签名后。

这样不会被属性值内部的 `>`、换行或复杂表达式影响。

## 注入规则

插件只处理满足条件的文件和节点：

- 只处理用户项目目录内的 `.vue` 文件。
- 只处理 SFC 的 HTML template。
- 非 HTML template，例如 `lang="pug"`，第一阶段跳过。
- 只处理 Vue AST 中 `tagType === ElementTypes.ELEMENT` 的普通 DOM 元素。
- 跳过已有 `data-loc` 的元素，保证幂等。
- 跳过 `script`、`style`。
- 组件标签本身不注入，但组件内部普通 DOM 会在对应组件文件内注入。

行号计算规则：

```text
最终行号 = template 内容起始行号 + AST 节点在 template 内的起始行号 - 1
```

路径规则：

- 使用相对项目根目录的路径。
- 统一使用 `/` 分隔符。
- 不暴露本机绝对路径。

## 前端选中元素信息

前端可视化编辑脚本在用户点击元素时读取：

```ts
element.getAttribute('data-loc')
```

并将其作为 `sourceLoc` 放入 `ElementInfo`。发送给 AI 的选中元素信息应包含：

- 源码位置：`src/pages/Home.vue:75`
- 标签名。
- id。
- class。
- 当前文本。
- selector。
- 页面路径。
- 样式摘要。
- 元素矩形信息。

如果没有 `data-loc`，保留旧 selector 降级流程，并提示“未获取到源码位置，将尝试自动定位”。

## 后端定位策略

当用户消息包含源码位置时，后端进入增量修改定位策略：

1. 校验 `data-loc` 路径必须是相对路径。
2. 禁止绝对路径。
3. 禁止 `../` 越界。
4. 优先读取指定文件行号附近源码。
5. 校验附近代码是否匹配标签、class 或当前文本。
6. 匹配成功后，只修改目标元素相关的最小代码片段。
7. 匹配失败时，再回退到目录读取和文件搜索定位。

新增只读工具：

```text
readFileRange(relativeFilePath, startLine, endLine)
```

第一阶段仍使用现有 `modifyFile` 做实际源码修改，不新增行级写入工具。

## 生成流中断后的工作流变更

本次排查发现一个独立但相关的生成稳定性问题：当 AI ReactAgent 流式生成过程中连接提前关闭时，部分文件可能已经写入磁盘，但 Graph 工作流会直接失败，导致后续质量检查和构建节点没有机会运行。

典型现象：

```text
AI 代码生成失败: Connection prematurely closed BEFORE response
```

真实结果可能是半成品项目已经落盘，例如 `src/main.js` 引用了不存在的 `./router`。旧链路会直接在页面显示失败，构建回修节点无法触发。

新链路调整为：

- `ReactAgentCodeGenerateNode` 捕获生成流异常。
- 输出 `generation_warning` 事件。
- 保留已生成文件目录。
- 继续进入质量检查和构建节点。
- 构建节点暴露真实错误，例如 `Could not resolve "./router" from "src/main.js"`。
- 复用已有构建失败回修路由，让 AI 带着真实构建错误再次生成/修复。

这个变更不是隐藏错误，而是把“传输层生成中断”转换为“继续检查半成品项目”的可恢复流程。

## 构建流程

```mermaid
flowchart TD
  A["用户创建或修改 Vue 工程"] --> B["AI ReactAgent 写入项目文件"]
  B --> C{"生成流是否正常结束"}
  C -->|是| D["质量检查"]
  C -->|否| E["输出 generation_warning"]
  E --> D
  D --> F{"质量是否通过"}
  F -->|否| G["回到代码生成节点修复"]
  F -->|是| H["VueProjectBuilder 预览构建"]
  H --> I["创建系统临时 Vite config"]
  I --> J["合并用户 vite.config.js"]
  J --> K["pre 插件用 Vue AST 注入 data-loc"]
  K --> L["npm run build -- --config temp-config"]
  L --> M{"构建是否成功"}
  M -->|是| N["dist 产物带 data-loc，可视化编辑可定位源码"]
  M -->|否| O["记录真实构建错误"]
  O --> G
```

## 安全边界

路径安全：

- `data-loc` 只能作为定位线索，不是信任输入。
- 所有路径仍必须走现有项目目录安全校验。
- 禁止绝对路径和路径越界。

源码安全：

- 插件只返回 Vite transform 后的内存结果。
- 不写回 `.vue` 文件。
- 不要求 AI 手写 `data-loc`。
- 不在项目目录创建额外映射文件。

部署安全：

- 预览构建可以暴露源码相对路径。
- 部署构建默认不使用预览埋点 config。
- 部署产物默认不带 `data-loc`。

## 当前局限

- 只覆盖 Vue 工程模式。
- 只覆盖 HTML template，`lang="pug"` 暂时跳过。
- `data-loc` 使用元素起始行号，不能唯一标识同一行多个相同元素；后端仍需结合标签、class、文本做二次校验。
- 组件标签本身不注入，用户选中组件根 DOM 时定位到实际渲染 DOM 所在组件文件。
- 第一阶段没有结构化编辑面板，仍通过聊天工作流触发修改。
- 第一阶段没有 AST 写入工具，复杂改动仍依赖 AI 使用 `modifyFile` 做局部替换。

## 验收标准

- 检查 `src/**/*.vue`，确认源码中没有 `data-loc`。
- 预览构建后检查 `dist`，确认普通 DOM 元素带 `data-loc`。
- 部署构建默认不带 `data-loc`。
- 对含有 `v-if="count > 0"` 的模板构建成功。
- 对多行属性、`:style`、事件表达式、自闭合标签构建成功。
- 组件标签本身不注入，组件内部 DOM 正常注入。
- 选中带 `data-loc` 的元素时，前端消息包含源码位置。
- 对没有 `data-loc` 的元素，旧 selector 降级流程仍可用。
- 构造非法源码位置，后端拒绝越界路径。
- AI 生成流中断后，页面不直接终止在连接错误，而是继续进入构建检查并展示真实构建错误。

## 已覆盖测试

- `VueProjectBuilderTest`
  - 校验临时 config 位于项目目录外。
  - 校验只使用 `data-loc`，不包含 `data-element-id`。
  - 校验使用 `@vue/compiler-sfc`、`@vue/compiler-dom` 和 `magic-string`。
  - 校验源码不被污染，dist 中包含 `data-loc`。
  - 校验自闭合标签、属性表达式中的 `>`、多行指令和组件标签场景。

- `ReactAgentCodeGenerateNodeTest`
  - 校验生成节点清理旧构建失败状态。
  - 校验生成流在部分文件已写入后异常中断时，会输出 `generation_warning` 并继续工作流。

## 后续演进

- 增加结构化视觉编辑面板，把文案、颜色、间距、显隐等常见改动转为确定性修改。
- 引入 AST/模板级 patch 工具，降低 `modifyFile` 字符串替换的不确定性。
- 为同一行多个元素增加更细粒度定位，例如列号或 AST path，但仍不引入持久映射文件。
- 将预览构建产物中的源码路径暴露策略做成环境开关。
- 将 HTML 和 multi_file 模式逐步升级为类似源码定位机制。
