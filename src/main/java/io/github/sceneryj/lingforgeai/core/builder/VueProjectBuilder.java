package io.github.sceneryj.lingforgeai.core.builder;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Vue 项目构建服务。
 *
 * <p>生成阶段和部署阶段都会用到构建能力。生成阶段需要立即构建以便预览，
 * 部署阶段则可以在 dist 未过期时复用已有产物，减少重复 npm install/build 的耗时。</p>
 */
@Slf4j
@Component
public class VueProjectBuilder {

    public static final String PREVIEW_INSTRUMENTATION_MARKER = ".preview-instrumented";

    private final VuePreviewInstrumentationConfigFactory previewInstrumentationConfigFactory;

    public VueProjectBuilder() {
        this(new VuePreviewInstrumentationConfigFactory());
    }

    public VueProjectBuilder(VuePreviewInstrumentationConfigFactory previewInstrumentationConfigFactory) {
        this.previewInstrumentationConfigFactory = previewInstrumentationConfigFactory;
    }

    /**
     * 构建结果使用结构化对象返回，调用方可以把失败原因展示到 SSE 或接口错误中。
     */
    public record BuildResult(boolean success, String message) {
    }

    /**
     * 异步构建 Vue 项目
     *
     * @param projectPath
     */
    public void buildProjectAsync(String projectPath) {
        Thread.ofVirtual().name("vue-builder-" + System.currentTimeMillis())
                .start(() -> {
                    try {
                        buildProject(projectPath);
                    } catch (Exception e) {
                        log.error("异步构建 Vue 项目时发生异常: {}", e.getMessage(), e);
                    }
                });
    }

    /**
     * 构建 Vue 项目
     *
     * @param projectPath 项目根目录路径
     * @return 是否构建成功
     */
    public boolean buildProject(String projectPath) {
        return buildProjectWithResult(projectPath, false).success();
    }

    /**
     * 构建 Vue 项目，并返回可展示的构建结果。
     *
     * @param projectPath 项目根目录路径
     * @return 构建结果
     */
    public BuildResult buildProjectWithResult(String projectPath) {
        return buildProjectWithResult(projectPath, false);
    }

    /**
     * 构建 Vue 项目，并返回可展示的构建结果。
     *
     * @param projectPath 项目根目录路径
     * @param reuseDist   dist 存在时是否直接复用
     * @return 构建结果
     */
    public BuildResult buildProjectWithResult(String projectPath, boolean reuseDist) {
        File projectDir = new File(projectPath);
        if (!projectDir.exists() || !projectDir.isDirectory()) {
            String message = "项目目录不存在：" + projectPath;
            log.error(message);
            return new BuildResult(false, message);
        }
        // 检查是否有 package.json 文件
        File packageJsonFile = new File(projectDir, "package.json");
        if (!packageJsonFile.exists()) {
            String message = "项目目录中没有 package.json 文件：" + projectPath;
            log.error(message);
            return new BuildResult(false, message);
        }
        Path projectDirPath = projectDir.toPath();
        Path distDir = projectDirPath.resolve("dist");
        if (reuseDist && isDistReusable(projectDir, distDir)) {
            return reuseExistingDist(distDir);
        }
        log.info("开始构建 Vue 项目：{}", projectPath);
        // 执行 npm install
        BuildResult installResult = executeNpmInstall(projectDirPath);
        if (!installResult.success()) {
            log.error("npm install 执行失败：{}", projectPath);
            return installResult;
        }
        // 执行 npm run build
        boolean previewInstrumentation = !reuseDist;
        BuildResult buildResult = executeNpmBuild(projectDirPath, previewInstrumentation);
        if (!buildResult.success()) {
            log.error("npm run build 执行失败：{}", projectPath);
            return buildResult;
        }
        // 验证 dist 目录是否生成
        if (!Files.exists(distDir) || !Files.isDirectory(distDir)) {
            String message = "构建完成但 dist 目录未生成：" + projectPath;
            log.error(message);
            return new BuildResult(false, message);
        }
        if (previewInstrumentation) {
            markPreviewInstrumented(distDir);
        } else {
            removePreviewInstrumentationMarker(distDir);
        }
        log.info("Vue 项目构建成功，dist 目录：{}", projectPath);
        return new BuildResult(true, "Vue 项目构建成功，预览已准备就绪");
    }

    protected BuildResult reuseExistingDist(Path distDir) {
        log.info("复用已存在的 Vue 项目构建产物：{}", distDir.toAbsolutePath());
        return new BuildResult(true, "Vue 项目构建产物已存在，已复用");
    }

    /**
     * 执行 npm install 命令
     */
    protected BuildResult executeNpmInstall(Path projectDir) {
        log.info("执行 npm install...");
        return executeCommand(projectDir.toFile(), 300, buildCommand("npm"), "install"); // 5分钟超时
    }

    /**
     * 执行 npm run build 命令
     */
    protected BuildResult executeNpmBuild(Path projectDir, boolean previewInstrumentation) {
        log.info("执行 npm run build，previewInstrumentation={}", previewInstrumentation);
        if (!previewInstrumentation) {
            return executeCommand(projectDir.toFile(), 180, buildCommand("npm"), "run", "build"); // 3分钟超时
        }
        Path tempConfig = null;
        try {
            tempConfig = previewInstrumentationConfigFactory.createTempConfig(projectDir);
            return executeCommand(projectDir.toFile(), 180, buildCommand("npm"), "run", "build", "--",
                    "--config", tempConfig.toString());
        } catch (Exception e) {
            log.error("创建预览埋点 Vite 配置失败: {}", e.getMessage(), e);
            return new BuildResult(false, "创建预览埋点 Vite 配置失败：" + e.getMessage());
        } finally {
            if (tempConfig != null) {
                try {
                    Files.deleteIfExists(tempConfig);
                } catch (Exception e) {
                    log.warn("删除临时 Vite 配置失败: {}", tempConfig);
                }
            }
        }
    }

    /**
     * 根据操作系统构造命令
     *
     * @param baseCommand
     * @return
     */
    private String buildCommand(String baseCommand) {
        if (isWindows()) {
            return baseCommand + ".cmd";
        }
        return baseCommand;
    }

    /**
     * 操作系统检测
     *
     * @return
     */
    private boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("windows");
    }

    /**
     * 执行命令
     *
     * @param workingDir     工作目录
     * @param timeoutSeconds 超时时间（秒）
     * @param commandParts   命令参数
     * @return 是否执行成功
     */
    private BuildResult executeCommand(File workingDir, int timeoutSeconds, String... commandParts) {
        String command = String.join(" ", commandParts);
        try {
            log.info("在目录 {} 中执行命令: {}", workingDir.getAbsolutePath(), command);
            Process process = new ProcessBuilder(commandParts)
                    .directory(workingDir)
                    .redirectErrorStream(true)
                    .start();
            // 构建输出可能较长，异步读取避免进程因 stdout 缓冲区写满而卡住。
            CompletableFuture<String> outputFuture = CompletableFuture.supplyAsync(() -> readProcessOutput(process));
            // 等待进程完成，设置超时
            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                log.error("命令执行超时（{}秒），强制终止进程", timeoutSeconds);
                process.destroyForcibly();
                String output = getProcessOutput(outputFuture);
                if (StrUtil.isNotBlank(output)) {
                    log.error("命令超时输出：\n{}", abbreviateOutput(output));
                }
                return new BuildResult(false, command + " 执行超时");
            }
            int exitCode = process.exitValue();
            String output = getProcessOutput(outputFuture);
            if (exitCode == 0) {
                log.info("命令执行成功: {}", command);
                if (StrUtil.isNotBlank(output)) {
                    log.debug("命令输出：\n{}", abbreviateOutput(output));
                }
                return new BuildResult(true, command + " 执行成功");
            }
            String failureMessage = command + " 执行失败，退出码: " + exitCode;
            log.error("{}，输出：\n{}", failureMessage, abbreviateOutput(output));
            return new BuildResult(false, failureMessage + "\n" + abbreviateOutput(output));
        } catch (Exception e) {
            log.error("执行命令失败: {}, 错误信息: {}", command, e.getMessage());
            return new BuildResult(false, command + " 执行失败：" + e.getMessage());
        }
    }

    private String readProcessOutput(Process process) {
        try (var inputStream = process.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.warn("读取命令输出失败: {}", e.getMessage());
            return "";
        }
    }

    private String getProcessOutput(CompletableFuture<String> outputFuture) {
        try {
            return outputFuture.get(2, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("获取命令输出失败: {}", e.getMessage());
            return "";
        }
    }

    private String abbreviateOutput(String output) {
        if (StrUtil.isBlank(output)) {
            return "";
        }
        String normalized = output.trim();
        int maxLength = 4000;
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return StrUtil.format("{}\n...（输出过长，已截断，原始长度 {}）",
                normalized.substring(0, maxLength), normalized.length());
    }

    private boolean isDistReusable(File projectDir, Path distDir) {
        if (!Files.exists(distDir) || !Files.isDirectory(distDir)) {
            return false;
        }
        if (Files.exists(distDir.resolve(PREVIEW_INSTRUMENTATION_MARKER))) {
            return false;
        }
        // dist 的最新修改时间不早于源码最新修改时间时，认为当前构建产物仍可部署。
        long distLastModified = newestModifiedTime(distDir.toFile(), true);
        long sourceLastModified = newestModifiedTime(projectDir, false);
        return distLastModified >= sourceLastModified;
    }

    private void markPreviewInstrumented(Path distDir) {
        try {
            Files.writeString(distDir.resolve(PREVIEW_INSTRUMENTATION_MARKER), "preview");
        } catch (Exception e) {
            log.warn("写入预览埋点构建标记失败: {}", e.getMessage());
        }
    }

    private void removePreviewInstrumentationMarker(Path distDir) {
        try {
            Files.deleteIfExists(distDir.resolve(PREVIEW_INSTRUMENTATION_MARKER));
        } catch (Exception e) {
            log.warn("删除预览埋点构建标记失败: {}", e.getMessage());
        }
    }

    private long newestModifiedTime(File root, boolean includeBuildArtifacts) {
        File[] files = root.listFiles();
        if (files == null || files.length == 0) {
            return root.lastModified();
        }
        long newest = root.lastModified();
        for (File file : files) {
            if (!includeBuildArtifacts && shouldIgnoreForSourceChange(file.getName())) {
                continue;
            }
            long modifiedTime = file.isDirectory()
                    ? newestModifiedTime(file, includeBuildArtifacts)
                    : file.lastModified();
            newest = Math.max(newest, modifiedTime);
        }
        return newest;
    }

    private boolean shouldIgnoreForSourceChange(String fileName) {
        // 构建产物、依赖目录和日志不会改变源码语义，不能因为这些文件变化触发重复构建。
        return "dist".equals(fileName)
                || "node_modules".equals(fileName)
                || ".git".equals(fileName)
                || fileName.endsWith(".log");
    }

}
