package com.yupi.yuaicodemother.core.builder;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 构建 Vue 项目
 */
@Slf4j
@Component
public class VueProjectBuilder {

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
        return buildProjectWithResult(projectPath).success();
    }

    /**
     * 构建 Vue 项目，并返回可展示的构建结果。
     *
     * @param projectPath 项目根目录路径
     * @return 构建结果
     */
    public BuildResult buildProjectWithResult(String projectPath) {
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
        log.info("开始构建 Vue 项目：{}", projectPath);
        // 执行 npm install
        BuildResult installResult = executeNpmInstall(projectDir);
        if (!installResult.success()) {
            log.error("npm install 执行失败：{}", projectPath);
            return installResult;
        }
        // 执行 npm run build
        BuildResult buildResult = executeNpmBuild(projectDir);
        if (!buildResult.success()) {
            log.error("npm run build 执行失败：{}", projectPath);
            return buildResult;
        }
        // 验证 dist 目录是否生成
        File distDir = new File(projectDir, "dist");
        if (!distDir.exists() || !distDir.isDirectory()) {
            String message = "构建完成但 dist 目录未生成：" + projectPath;
            log.error(message);
            return new BuildResult(false, message);
        }
        log.info("Vue 项目构建成功，dist 目录：{}", projectPath);
        return new BuildResult(true, "Vue 项目构建成功，预览已准备就绪");
    }

    /**
     * 执行 npm install 命令
     */
    private BuildResult executeNpmInstall(File projectDir) {
        log.info("执行 npm install...");
        return executeCommand(projectDir, 300, buildCommand("npm"), "install"); // 5分钟超时
    }

    /**
     * 执行 npm run build 命令
     */
    private BuildResult executeNpmBuild(File projectDir) {
        log.info("执行 npm run build...");
        return executeCommand(projectDir, 180, buildCommand("npm"), "run", "build"); // 3分钟超时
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

}
