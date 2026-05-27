package io.github.sceneryj.lingforgeai.core.builder;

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

                // 产物里只暴露相对路径，例如 src/views/LoginPage.vue，不暴露本机绝对路径。
                function relativeId(id) {
                  return path.relative(projectRoot, id).split(path.sep).join('/');
                }

                function requireFromProject(specifier, fallbackPackageNames = []) {
                  const errors = [];
                  const loadWith = (moduleRequire) => {
                    try {
                      return moduleRequire(specifier);
                    } catch (error) {
                      errors.push(error);
                      return null;
                    }
                  };
                  const direct = loadWith(require);
                  if (direct) {
                    return direct;
                  }
                  // npm/pnpm/yarn 的依赖铺设方式可能不同。如果编译器包不是项目顶层依赖，
                  // 就沿着 @vitejs/plugin-vue、@vue/compiler-sfc 等已安装包的位置继续解析。
                  for (const packageName of fallbackPackageNames) {
                    try {
                      const packageJsonPath = require.resolve(`${packageName}/package.json`);
                      const packageRequire = createRequire(packageJsonPath);
                      const resolved = loadWith(packageRequire);
                      if (resolved) {
                        return resolved;
                      }
                    } catch (error) {
                      errors.push(error);
                    }
                  }
                  throw new Error(`无法从生成项目依赖中加载 ${specifier}: ${errors.map((error) => error.message).join('; ')}`);
                }

                // 预览埋点直接复用 Vue 官方编译器解析 SFC 和 template AST，避免用正则/自写
                // HTML 扫描器猜测模板结构。这样 Vue 指令、插值、属性表达式、多行属性等语法
                // 都交给与 @vitejs/plugin-vue 同源的解析器处理。
                const { parse: parseSfc } = requireFromProject('@vue/compiler-sfc', ['@vitejs/plugin-vue']);
                const { parse: parseTemplate, NodeTypes, ElementTypes } = requireFromProject('@vue/compiler-dom', ['@vue/compiler-sfc', '@vitejs/plugin-vue']);
                const MagicStringModule = requireFromProject('magic-string', ['@vue/compiler-sfc', 'vite']);
                const MagicString = MagicStringModule.default || MagicStringModule;

                function shouldInstrumentElement(node) {
                  return node.type === NodeTypes.ELEMENT
                    && node.tagType === ElementTypes.ELEMENT
                    && !['script', 'style'].includes(node.tag.toLowerCase());
                }

                function hasDataLoc(node) {
                  return node.props.some((prop) => prop.type === NodeTypes.ATTRIBUTE && prop.name === 'data-loc');
                }

                function walkTemplateAst(node, visitor) {
                  visitor(node);
                  for (const child of node.children || []) {
                    walkTemplateAst(child, visitor);
                  }
                }

                function dataLocInsertOffset(node) {
                  // Vue compiler-dom 已经解析出了每个属性/指令的精确 loc。插入位置直接
                  // 取最后一个属性的结束 offset；没有属性时插到标签名后面。这样完全不需要
                  // 再扫描起始标签，也不会被 v-if="count > 0" 里的 > 干扰。
                  if (node.props.length > 0) {
                    return Math.max(...node.props.map((prop) => prop.loc.end.offset));
                  }
                  return node.loc.start.offset + 1 + node.tag.length;
                }

                function injectDataLocInTemplate(templateSource, id, templateStartLine) {
                  const relativePath = relativeId(id);
                  const ast = parseTemplate(templateSource, { comments: false });
                  const magic = new MagicString(templateSource);
                  walkTemplateAst(ast, (node) => {
                    if (!shouldInstrumentElement(node) || hasDataLoc(node)) {
                      return;
                    }
                    const insertOffset = dataLocInsertOffset(node);
                    const loc = `${relativePath}:${templateStartLine + node.loc.start.line - 1}`;
                    magic.appendLeft(insertOffset, ` data-loc="${loc}"`);
                  });
                  return magic.toString();
                }

                function injectDataLoc(source, id) {
                  const { descriptor } = parseSfc(source, { filename: relativeId(id) });
                  if (!descriptor.template) {
                    return source;
                  }
                  // 非 HTML template（例如 pug）不是 Vue compiler-dom 的解析输入，
                  // 第一阶段直接跳过，交给原项目构建流程处理，避免预览埋点制造额外失败。
                  if (descriptor.template.lang && descriptor.template.lang !== 'html') {
                    return source;
                  }
                  const template = descriptor.template;
                  const magic = new MagicString(source);
                  magic.overwrite(
                    template.loc.start.offset,
                    template.loc.end.offset,
                    injectDataLocInTemplate(template.content, id, template.loc.start.line)
                  );
                  return magic.toString();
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
