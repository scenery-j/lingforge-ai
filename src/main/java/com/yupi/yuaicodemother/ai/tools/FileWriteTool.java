package com.yupi.yuaicodemother.ai.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.json.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * 文件写入工具
 * 支持 AI 通过工具调用的方式写入文件
 */
@Slf4j
@Component
public class FileWriteTool implements ToolDisplayFormatter {

    @Tool(name = ToolNames.WRITE_FILE, description = "写入完整文件内容到指定相对路径；如果文件已存在会覆盖原文件")
    public String writeFile(
            @ToolParam(description = "文件的相对路径，例如 src/pages/HomePage.vue")
            String relativeFilePath,
            @ToolParam(description = "要写入文件的完整内容，不要包含 Markdown 代码块标记")
            String content,
            ToolContext toolContext
    ) {
        try {
            Long appId = ToolContextUtils.getAppId(toolContext);
            Path path = ToolFileResolver.resolveInProject(appId, relativeFilePath);
            // 创建父目录（如果不存在）
            Path parentDir = path.getParent();
            if (parentDir != null) {
                Files.createDirectories(parentDir);
            }
            // 写入文件内容
            Files.write(path, content.getBytes(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);
            log.info("成功写入文件: {}", path.toAbsolutePath());
            // 注意要返回相对路径，不能让 AI 把文件绝对路径返回给用户
            return "文件写入成功: " + relativeFilePath;
        } catch (IOException e) {
            String errorMessage = "文件写入失败: " + relativeFilePath + ", 错误: " + e.getMessage();
            log.error(errorMessage, e);
            return errorMessage;
        }
    }

    @Override
    public String getToolName() {
        return ToolNames.WRITE_FILE;
    }

    @Override
    public String getDisplayName() {
        return "写入文件";
    }

    @Override
    public String generateToolExecutedResult(JSONObject arguments) {
        String relativeFilePath = arguments.getStr("relativeFilePath");
        String suffix = FileUtil.getSuffix(relativeFilePath);
        String content = arguments.getStr("content");
        int length = content == null ? 0 : content.length();
        return String.format("""
                        [工具调用] %s %s
                        内容长度：%d 字符
                        ```%s
                        %s
                        ```
                        """, getDisplayName(), relativeFilePath, length, suffix, abbreviateForDisplay(content));
    }
}
