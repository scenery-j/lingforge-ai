package io.github.sceneryj.lingforgeai.ai.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Set;

/**
 * Vue 工程文件操作服务。
 *
 * <p>所有 {@code @Tool} 方法最终都委托到这里，保证路径解析、安全校验、异常包装和日志行为只有一份。
 * 这样工具类可以保持为薄适配层，便于后续新增工具或调整 Spring AI 注解参数。</p>
 */
@Slf4j
@Service
public class ProjectFileOperator {

    /**
     * 保护项目骨架文件，避免模型在“清理文件”或“重写结构”时误删入口与构建配置。
     */
    private static final Set<String> IMPORTANT_FILES = Set.of(
            "package.json", "package-lock.json", "yarn.lock", "pnpm-lock.yaml",
            "vite.config.js", "vite.config.ts", "vue.config.js",
            "tsconfig.json", "tsconfig.app.json", "tsconfig.node.json",
            "index.html", "main.js", "main.ts", "App.vue", ".gitignore", "README.md"
    );

    /**
     * 读取目录时默认隐藏的目录和文件。
     *
     * <p>node_modules、dist 等目录内容体量很大，返回给模型会浪费上下文窗口，也可能诱导模型修改构建产物。</p>
     */
    private static final Set<String> IGNORED_NAMES = Set.of(
            "node_modules", ".git", "dist", "build", ".DS_Store",
            ".env", "target", ".mvn", ".idea", ".vscode", "coverage"
    );

    private static final Set<String> IGNORED_EXTENSIONS = Set.of(
            ".log", ".tmp", ".cache", ".lock"
    );

    private final ToolExecutionModeRegistry toolExecutionModeRegistry;

    public ProjectFileOperator(ToolExecutionModeRegistry toolExecutionModeRegistry) {
        this.toolExecutionModeRegistry = toolExecutionModeRegistry;
    }

    public String writeFile(String relativeFilePath, String content, ToolContext toolContext) {
        try {
            Path path = resolve(toolContext, relativeFilePath);
            Long appId = ToolContextUtils.getAppId(toolContext);
            boolean incrementalMode = toolExecutionModeRegistry.isIncrementalMode(appId);
            boolean existedBeforeWrite = Files.exists(path);
            log.debug("准备写入文件，appId={}, path={}, incrementalMode={}, exists={}",
                    appId, relativeFilePath, incrementalMode, existedBeforeWrite);
            if (incrementalMode && existedBeforeWrite) {
                return "已跳过：增量修改模式不允许使用 writeFile 覆盖已存在文件，请先 readFile 后使用 modifyFile 局部修改 - "
                        + relativeFilePath;
            }
            Path parentDir = path.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
            }
            Files.writeString(path, StrUtil.nullToDefault(content, ""),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            log.info("成功写入文件: {}", path.toAbsolutePath());
            return "文件写入成功（" + (existedBeforeWrite ? "覆盖文件" : "新建文件") + "）: " + relativeFilePath;
        } catch (Exception e) {
            return toErrorMessage("文件写入失败", relativeFilePath, e);
        }
    }

    public String modifyFile(String relativeFilePath, String oldContent, String newContent, ToolContext toolContext) {
        try {
            Path path = resolve(toolContext, relativeFilePath);
            if (!Files.exists(path) || !Files.isRegularFile(path)) {
                return "错误：文件不存在或不是文件 - " + relativeFilePath;
            }
            String originalContent = Files.readString(path);
            if (!originalContent.contains(oldContent)) {
                // 不做模糊替换，避免模型给出不精确片段时误伤文件其它位置。
                return "警告：文件中未找到要替换的内容，文件未修改 - " + relativeFilePath;
            }
            String modifiedContent = originalContent.replace(oldContent, StrUtil.nullToDefault(newContent, ""));
            if (originalContent.equals(modifiedContent)) {
                return "信息：替换后文件内容未发生变化 - " + relativeFilePath;
            }
            Files.writeString(path, modifiedContent, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            log.info("成功修改文件: {}", path.toAbsolutePath());
            return "文件修改成功: " + relativeFilePath;
        } catch (Exception e) {
            return toErrorMessage("修改文件失败", relativeFilePath, e);
        }
    }

    public String readFile(String relativeFilePath, ToolContext toolContext) {
        try {
            Path path = resolve(toolContext, relativeFilePath);
            if (!Files.exists(path) || !Files.isRegularFile(path)) {
                return "错误：文件不存在或不是文件 - " + relativeFilePath;
            }
            return Files.readString(path);
        } catch (Exception e) {
            return toErrorMessage("读取文件失败", relativeFilePath, e);
        }
    }

    public String readFileRange(String relativeFilePath, Integer startLine, Integer endLine, ToolContext toolContext) {
        try {
            Path path = resolve(toolContext, relativeFilePath);
            if (!Files.exists(path) || !Files.isRegularFile(path)) {
                return "错误：文件不存在或不是文件 - " + relativeFilePath;
            }
            List<String> lines = Files.readAllLines(path);
            if (lines.isEmpty()) {
                return "";
            }
            int normalizedStart = Math.max(1, startLine == null ? 1 : startLine);
            int normalizedEnd = Math.max(normalizedStart, endLine == null ? normalizedStart : endLine);
            normalizedStart = Math.min(normalizedStart, lines.size());
            normalizedEnd = Math.min(normalizedEnd, lines.size());
            StringBuilder result = new StringBuilder();
            for (int lineNo = normalizedStart; lineNo <= normalizedEnd; lineNo++) {
                result.append(lineNo)
                        .append(": ")
                        .append(lines.get(lineNo - 1))
                        .append('\n');
            }
            return result.toString();
        } catch (Exception e) {
            return toErrorMessage("读取文件范围失败", relativeFilePath, e);
        }
    }

    public String deleteFile(String relativeFilePath, ToolContext toolContext) {
        try {
            Path path = resolve(toolContext, relativeFilePath);
            if (!Files.exists(path)) {
                return "警告：文件不存在，无需删除 - " + relativeFilePath;
            }
            if (!Files.isRegularFile(path)) {
                return "错误：指定路径不是文件，无法删除 - " + relativeFilePath;
            }
            String fileName = path.getFileName().toString();
            if (isImportantFile(fileName)) {
                return "错误：不允许删除重要文件 - " + fileName;
            }
            Files.delete(path);
            log.info("成功删除文件: {}", path.toAbsolutePath());
            return "文件删除成功: " + relativeFilePath;
        } catch (Exception e) {
            return toErrorMessage("删除文件失败", relativeFilePath, e);
        }
    }

    public String readDir(String relativeDirPath, ToolContext toolContext) {
        try {
            Path path = resolve(toolContext, relativeDirPath);
            File targetDir = path.toFile();
            if (!targetDir.exists() || !targetDir.isDirectory()) {
                return "错误：目录不存在或不是目录 - " + relativeDirPath;
            }
            StringBuilder structure = new StringBuilder("项目目录结构:\n");
            List<File> allFiles = FileUtil.loopFiles(targetDir, file -> !shouldIgnore(file.getName()));
            allFiles.stream()
                    .sorted((f1, f2) -> {
                        int depth1 = getRelativeDepth(targetDir, f1);
                        int depth2 = getRelativeDepth(targetDir, f2);
                        if (depth1 != depth2) {
                            return Integer.compare(depth1, depth2);
                        }
                        return f1.getPath().compareTo(f2.getPath());
                    })
                    .forEach(file -> {
                        int depth = getRelativeDepth(targetDir, file);
                        structure.append("  ".repeat(depth)).append(file.getName()).append("\n");
                    });
            return structure.toString();
        } catch (Exception e) {
            return toErrorMessage("读取目录结构失败", relativeDirPath, e);
        }
    }

    private Path resolve(ToolContext toolContext, String relativePath) {
        // appId 来自 RunnableConfig metadata，确保工具操作落在当前应用自己的项目目录中。
        Long appId = ToolContextUtils.getAppId(toolContext);
        return ToolFileResolver.resolveInProject(appId, relativePath);
    }

    private boolean isImportantFile(String fileName) {
        return IMPORTANT_FILES.stream().anyMatch(file -> file.equalsIgnoreCase(fileName));
    }

    private int getRelativeDepth(File root, File file) {
        Path rootPath = root.toPath();
        Path filePath = file.toPath();
        return rootPath.relativize(filePath).getNameCount() - 1;
    }

    private boolean shouldIgnore(String fileName) {
        return IGNORED_NAMES.contains(fileName) || IGNORED_EXTENSIONS.stream().anyMatch(fileName::endsWith);
    }

    private String toErrorMessage(String action, String relativePath, Exception e) {
        String errorMessage = action + ": " + relativePath + ", 错误: " + e.getMessage();
        if (e instanceof IOException) {
            log.error(errorMessage, e);
        } else {
            log.warn(errorMessage, e);
        }
        return errorMessage;
    }
}
