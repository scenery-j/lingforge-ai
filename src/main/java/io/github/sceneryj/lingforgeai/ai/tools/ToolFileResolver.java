package io.github.sceneryj.lingforgeai.ai.tools;

import cn.hutool.core.util.StrUtil;
import io.github.sceneryj.lingforgeai.constant.AppConstant;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Agent 文件工具路径解析器。
 *
 * <p>模型提供的路径一律视为不可信输入：必须是相对路径，且 normalize 后仍位于当前应用目录内。
 * 该类是文件工具防路径穿越的最后一道边界。</p>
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
        // 例如 ../other-app 会在 normalize 后逃出 projectRoot，必须拒绝。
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
