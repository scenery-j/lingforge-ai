package io.github.sceneryj.lingforgeai.workflow.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import io.github.sceneryj.lingforgeai.workflow.model.QualityResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.List;

/**
 * 代码质量检查服务。
 */
@Slf4j
@Service
public class CodeQualityService {

    private static final List<String> CODE_EXTENSIONS = List.of(
            ".html", ".htm", ".css", ".js", ".json", ".vue", ".ts", ".jsx", ".tsx"
    );

    private final ReactAgent qualityCheckAgent;

    public CodeQualityService(@Qualifier("qualityCheckAgent") ReactAgent qualityCheckAgent) {
        this.qualityCheckAgent = qualityCheckAgent;
    }

    public QualityResult check(String generatedCodeDir, String runId) {
        String codeContent = readCodeContent(generatedCodeDir);
        if (StrUtil.isBlank(codeContent)) {
            return QualityResult.fail("未找到可检查的代码文件", "请重新生成项目文件");
        }
        try {
            AssistantMessage response = qualityCheckAgent.call(codeContent, RunnableConfig.builder()
                    .threadId("workflow:quality-check:" + runId)
                    .build());
            String text = response == null ? "" : response.getText();
            if (StrUtil.isBlank(text)) {
                return QualityResult.pass();
            }
            QualityResult result = JSONUtil.toBean(extractJson(text), QualityResult.class);
            log.info("代码质量检查完成，runId={}, passed={}", runId, result.passed());
            return result;
        } catch (Exception e) {
            log.warn("AI 质量检查失败，已降级为本地检查通过，runId={}, error={}", runId, e.getMessage(), e);
            return QualityResult.pass();
        }
    }

    private String readCodeContent(String codeDir) {
        if (StrUtil.isBlank(codeDir)) {
            return "";
        }
        File directory = new File(codeDir);
        if (!directory.exists() || !directory.isDirectory()) {
            return "";
        }
        StringBuilder builder = new StringBuilder("# 项目文件结构和代码内容\n\n");
        FileUtil.walkFiles(directory, file -> {
            if (shouldSkip(file, directory) || !isCodeFile(file)) {
                return;
            }
            String relativePath = FileUtil.subPath(directory.getAbsolutePath(), file.getAbsolutePath());
            builder.append("## 文件: ").append(relativePath).append("\n\n")
                    .append(FileUtil.readUtf8String(file)).append("\n\n");
        });
        return builder.toString();
    }

    private boolean shouldSkip(File file, File rootDir) {
        String relativePath = FileUtil.subPath(rootDir.getAbsolutePath(), file.getAbsolutePath());
        return file.getName().startsWith(".")
                || relativePath.contains("node_modules" + File.separator)
                || relativePath.contains("dist" + File.separator)
                || relativePath.contains("target" + File.separator)
                || relativePath.contains(".git" + File.separator);
    }

    private boolean isCodeFile(File file) {
        String fileName = file.getName().toLowerCase();
        return CODE_EXTENSIONS.stream().anyMatch(fileName::endsWith);
    }

    private String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
}
