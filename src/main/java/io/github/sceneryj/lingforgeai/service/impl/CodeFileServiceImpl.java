package io.github.sceneryj.lingforgeai.service.impl;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import io.github.sceneryj.lingforgeai.constant.AppConstant;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.model.entity.App;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.model.vo.CodeFileContentVO;
import io.github.sceneryj.lingforgeai.model.vo.CodeFileNodeVO;
import io.github.sceneryj.lingforgeai.service.AppService;
import io.github.sceneryj.lingforgeai.service.CodeFileService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 代码文件浏览服务实现。
 */
@Service
@Slf4j
public class CodeFileServiceImpl implements CodeFileService {

    private static final Set<String> IGNORED_NAMES = Set.of(
            "node_modules", ".git", "dist", "build", ".DS_Store",
            ".env", "target", ".mvn", ".idea", ".vscode", "coverage"
    );

    @Resource
    private AppService appService;

    @Override
    public List<CodeFileNodeVO> listCodeFiles(Long appId) {
        Path root = resolveRoot(appId);
        File rootFile = root.toFile();
        if (!rootFile.exists() || !rootFile.isDirectory()) {
            return List.of();
        }
        return buildTree(rootFile, rootFile);
    }

    @Override
    public CodeFileContentVO getCodeFileContent(Long appId, String relativePath) {
        Path root = resolveRoot(appId);
        Path target = resolvePath(root, relativePath);
        File file = target.toFile();
        if (!file.exists() || !file.isFile()) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "文件不存在");
        }
        if (!isPreviewable(file.getName())) {
            return CodeFileContentVO.builder()
                    .path(relativePath)
                    .name(file.getName())
                    .language("text")
                    .previewable(false)
                    .content("该文件暂不支持预览")
                    .build();
        }
        try {
            long size = Files.size(target);
            if (size > 1024 * 1024) {
                return CodeFileContentVO.builder()
                        .path(relativePath)
                        .name(file.getName())
                        .language(getLanguage(file.getName()))
                        .previewable(false)
                        .content("文件过大，暂不支持在线预览")
                        .build();
            }
            return CodeFileContentVO.builder()
                    .path(relativePath)
                    .name(file.getName())
                    .language(getLanguage(file.getName()))
                    .previewable(true)
                    .content(Files.readString(target, StandardCharsets.UTF_8))
                    .build();
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "读取文件失败：" + e.getMessage());
        }
    }

    private List<CodeFileNodeVO> buildTree(File root, File current) {
        File[] files = current.listFiles();
        if (files == null) {
            return List.of();
        }
        List<CodeFileNodeVO> nodes = new ArrayList<>();
        for (File file : files) {
            if (shouldIgnore(file.getName())) {
                continue;
            }
            String relativePath = root.toPath().relativize(file.toPath()).toString().replace('\\', '/');
            CodeFileNodeVO node = CodeFileNodeVO.builder()
                    .name(file.getName())
                    .path(relativePath)
                    .directory(file.isDirectory())
                    .previewable(file.isFile() && isPreviewable(file.getName()))
                    .language(file.isFile() ? getLanguage(file.getName()) : null)
                    .size(file.isFile() ? file.length() : null)
                    .children(file.isDirectory() ? buildTree(root, file) : List.of())
                    .build();
            nodes.add(node);
        }
        return nodes.stream()
                .sorted(Comparator.comparing(CodeFileNodeVO::isDirectory).reversed()
                        .thenComparing(CodeFileNodeVO::getName, String.CASE_INSENSITIVE_ORDER))
                .collect(Collectors.toList());
    }

    private Path resolveRoot(Long appId) {
        if (appId == null || appId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        }
        App app = appService.getById(appId);
        if (app == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        }
        String rootDirName = app.getCodeGenType() + "_" + appId;
        Path root = Paths.get(AppConstant.CODE_OUTPUT_ROOT_DIR, rootDirName).toAbsolutePath().normalize();
        return root;
    }

    private Path resolvePath(Path root, String relativePath) {
        String safeRelative = StrUtil.blankToDefault(relativePath, "");
        Path path = Paths.get(safeRelative);
        if (path.isAbsolute()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "不允许使用绝对路径");
        }
        Path resolved = root.resolve(path).normalize();
        if (!resolved.startsWith(root)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件路径越界");
        }
        return resolved;
    }

    private boolean shouldIgnore(String fileName) {
        return IGNORED_NAMES.contains(fileName);
    }

    private boolean isPreviewable(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        return lower.endsWith(".vue")
                || lower.endsWith(".ts")
                || lower.endsWith(".js")
                || lower.endsWith(".jsx")
                || lower.endsWith(".tsx")
                || lower.endsWith(".json")
                || lower.endsWith(".html")
                || lower.endsWith(".css")
                || lower.endsWith(".scss")
                || lower.endsWith(".md")
                || lower.endsWith(".txt");
    }

    private String getLanguage(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".vue")) return "vue";
        if (lower.endsWith(".ts") || lower.endsWith(".tsx")) return "typescript";
        if (lower.endsWith(".js") || lower.endsWith(".jsx")) return "javascript";
        if (lower.endsWith(".html")) return "html";
        if (lower.endsWith(".css") || lower.endsWith(".scss")) return "css";
        if (lower.endsWith(".json")) return "json";
        if (lower.endsWith(".md")) return "markdown";
        return "text";
    }
}
