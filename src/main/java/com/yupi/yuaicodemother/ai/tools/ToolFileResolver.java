package com.yupi.yuaicodemother.ai.tools;

import cn.hutool.core.util.StrUtil;
import com.yupi.yuaicodemother.constant.AppConstant;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Agent 文件工具路径解析器。
 */
public final class ToolFileResolver {

    private ToolFileResolver() {
    }

    public static Path resolveInProject(Long appId, String relativePath) {
        if (appId == null || appId <= 0) {
            throw new IllegalArgumentException("appId 无效");
        }
        String safeRelativePath = StrUtil.blankToDefault(relativePath, "");
        Path inputPath = Paths.get(safeRelativePath);
        if (inputPath.isAbsolute()) {
            throw new IllegalArgumentException("只允许使用相对路径");
        }
        Path projectRoot = getProjectRoot(appId);
        Path resolvedPath = projectRoot.resolve(inputPath).normalize();
        if (!resolvedPath.startsWith(projectRoot)) {
            throw new IllegalArgumentException("文件路径越界: " + relativePath);
        }
        return resolvedPath;
    }

    public static Path getProjectRoot(Long appId) {
        String projectDirName = "vue_project_" + appId;
        return Paths.get(AppConstant.CODE_OUTPUT_ROOT_DIR, projectDirName).toAbsolutePath().normalize();
    }
}
