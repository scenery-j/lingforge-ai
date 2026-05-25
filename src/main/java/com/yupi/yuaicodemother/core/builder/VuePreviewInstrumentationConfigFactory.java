package com.yupi.yuaicodemother.core.builder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 为 Vue 工程预览构建生成临时 Vite 配置。
 *
 * <p>可视化编辑需要在 iframe 里的 DOM 元素上看到源码位置，例如
 * {@code data-loc="src/views/Home.vue:42"}。这个属性只应该存在于预览构建产物，
 * 不能写回用户的 {@code .vue} 源码，也不能进入默认部署产物。因此这里通过
 * 一个临时 Vite config 追加 preview-only 插件，让注入发生在 Vite transform
 * 的内存阶段。</p>
 */
public class VuePreviewInstrumentationConfigFactory {

    /**
     * 创建一个系统临时目录下的 Vite config 文件。
     *
     * <p>Vite CLI 的 {@code --config} 只能接收真实文件路径，不能直接接收内存字符串。
     * 所以这里每次预览构建写出一份很小的临时 {@code .mjs} 文件，由
     * {@link VueProjectBuilder} 在构建结束后删除。文件不放进用户项目目录，避免污染源码。</p>
     */
    public Path createTempConfig(Path projectDir) throws IOException {
        Path configPath = Files.createTempFile("yu-preview-vite-", ".mjs");
        Files.writeString(configPath, buildConfigContent(projectDir.toAbsolutePath().normalize()));
        return configPath;
    }

    private String buildConfigContent(Path projectDir) {
        String projectRoot = toJsString(projectDir.toString());
        return """
                import { pathToFileURL } from 'node:url';
                import path from 'node:path';
                import fs from 'node:fs';
                import { createRequire } from 'node:module';

                // projectRoot 是当前用户生成的 Vue 工程目录。realpathSync 用于消除 macOS
                // /var 与 /private/var 等符号路径差异，避免后续 startsWith 判断误判。
                const projectRoot = fs.realpathSync(__PROJECT_ROOT__);

                // 从用户项目 package.json 创建 require，保证加载的是该项目自己的依赖版本。
                // 这对 AI 生成项目很重要：不同项目可能使用 Vite 4/5/7，不能假设平台前端
                // node_modules 里的 Vite 版本就是用户项目版本。
                const require = createRequire(path.join(projectRoot, 'package.json'));

                // Vite 4 的默认 CJS 入口只暴露 defineConfig，直接 import(require.resolve('vite'))
                // 会拿不到 loadConfigFromFile。这里显式导入 Vite 的 ESM Node API 入口，
                // 兼容 Vite 4/5/7，并继续基于用户项目自己的 vite 包解析路径。
                const vitePackageJsonPath = require.resolve('vite/package.json');
                const viteNodeEntry = path.join(path.dirname(vitePackageJsonPath), 'dist/node/index.js');
                const { loadConfigFromFile, mergeConfig } = await import(pathToFileURL(viteNodeEntry).href);
                const userConfigPath = path.join(projectRoot, 'vite.config.js');

                // 读取用户原始 vite.config.js，而不是替换它。这样用户配置里的 base、alias、
                // plugins、build 等仍然生效；平台只额外合入一个预览专用 data-loc 插件。
                const loaded = await loadConfigFromFile({ command: 'build', mode: 'production' }, userConfigPath, projectRoot);
                const userConfig = loaded?.config || {};

                // 根据源码字符串偏移量计算 1-based 行号。data-loc 的行号必须来自原始
                // .vue 文件，后端才能用 readFileRange 读取对应文件附近源码。
                function lineOf(source, index) {
                  return source.slice(0, index).split(/\\r\\n|\\r|\\n/).length;
                }

                // 产物里只暴露相对路径，例如 src/views/LoginPage.vue，不暴露本机绝对路径。
                function relativeId(id) {
                  return path.relative(projectRoot, id).split(path.sep).join('/');
                }

                // 只给真实 DOM 标签注入 data-loc。template/slot 等不是最终 DOM；
                // component、transition、teleport 等是 Vue 内置抽象节点；包含 '-' 的标签
                // 按自定义组件/自定义元素处理，避免把源码位置挂在非普通 DOM 组件入口上。
                function shouldInstrumentTag(tagName) {
                  return !tagName.includes('-') && !['template', 'slot', 'script', 'style', 'component', 'transition', 'keep-alive', 'teleport'].includes(tagName);
                }

                function injectDataLocInTemplate(templateSource, source, id, sourceOffset) {
                  const relativePath = relativeId(id);
                  // 这里在 @vitejs/plugin-vue 编译前处理 SFC template 的原始文本。
                  // 它不是完整 HTML 解析器，但足够覆盖 AI 生成 Vue 页面里的普通起始标签；
                  // 同时保留“已有 data-loc 不重复注入”的幂等性。
                  return templateSource.replace(/<([a-z][\\w-]*)(\\s[^<>]*)?>/gi, (match, tagName, rawAttrs = '', offset) => {
                    const lowerTagName = tagName.toLowerCase();
                    if (!shouldInstrumentTag(lowerTagName) || /\\sdata-loc\\s*=/.test(rawAttrs)) {
                      return match;
                    }
                    const loc = `${relativePath}:${lineOf(source, sourceOffset + offset)}`;
                    // 自闭合标签要把 data-loc 插到 / 之前：
                    // <img /> => <img data-loc="src/App.vue:3" />
                    // 否则会生成 <img / data-loc="..."> 这样的非法模板。
                    const selfClosing = /\\/\\s*$/.test(rawAttrs);
                    const attrs = selfClosing ? rawAttrs.replace(/\\/\\s*$/, '').trimEnd() : rawAttrs;
                    return `<${tagName}${attrs || ''} data-loc="${loc}"${selfClosing ? ' /' : ''}>`;
                  });
                }

                function injectDataLoc(source, id) {
                  // 只截取 <template>...</template> 中间的内容进行注入，script/style 保持原样。
                  // 如果 SFC 没有 template 或 template 不完整，就直接返回原文，让 Vite 自己报错或继续处理。
                  const templateOpen = source.match(/<template(?:\\s[^>]*)?>/i);
                  if (!templateOpen || templateOpen.index == null) {
                    return source;
                  }
                  const contentStart = templateOpen.index + templateOpen[0].length;
                  const closeIndex = source.indexOf('</template>', contentStart);
                  if (closeIndex < 0) {
                    return source;
                  }
                  const before = source.slice(0, contentStart);
                  const templateContent = source.slice(contentStart, closeIndex);
                  const after = source.slice(closeIndex);
                  return before + injectDataLocInTemplate(templateContent, source, id, contentStart) + after;
                }

                function previewDataLocPlugin() {
                  return {
                    name: 'yu-preview-data-loc',
                    // 必须在 Vue 插件前运行。Vue 插件会把 SFC template 编译成 render 函数，
                    // 之后再注入就很难稳定计算原始源码行号。
                    enforce: 'pre',
                    transform(code, id) {
                      const [filePath] = id.split('?');
                      // 只处理用户项目内的 .vue 文件，跳过 JS/CSS、node_modules 和虚拟模块。
                      if (!filePath.endsWith('.vue')) {
                        return null;
                      }
                      if (!filePath.startsWith(projectRoot)) {
                        return null;
                      }
                      // 返回 transform 后的内存结果，不写回磁盘，所以用户源码不会出现 data-loc。
                      return { code: injectDataLoc(code, filePath), map: null };
                    }
                  };
                }

                // 平台插件放在前面，并通过 enforce: 'pre' 抢在 @vitejs/plugin-vue 之前执行。
                // 用户原始 Vite 配置仍然参与最终构建；部署构建不会使用这个临时 config。
                export default mergeConfig({
                  plugins: [previewDataLocPlugin()]
                }, userConfig);
                """.replace("__PROJECT_ROOT__", projectRoot);
    }

    private String toJsString(String value) {
        return "'" + value
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\n", "\\n")
                .replace("\r", "\\r") + "'";
    }
}
