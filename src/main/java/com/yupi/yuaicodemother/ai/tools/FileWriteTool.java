package com.yupi.yuaicodemother.ai.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.json.JSONObject;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 文件写入工具
 * 支持 AI 通过工具调用的方式写入文件
 */
@Order(10)
@Component
public class FileWriteTool implements VueProjectTool {

    private final ProjectFileOperator projectFileOperator;

    public FileWriteTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Override
    public String toolName() {
        return ToolNames.WRITE_FILE;
    }

    @Override
    public String displayName() {
        return "写入文件";
    }

    @Override
    public String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, JSONObject arguments) {
        String relativeFilePath = arguments.getStr("relativeFilePath");
        String suffix = FileUtil.getSuffix(relativeFilePath);
        String content = arguments.getStr("content");
        int length = content == null ? 0 : content.length();
        return String.format("""
                [工具调用] 写入文件 %s
                内容长度：%d 字符
                ```%s
                %s
                ```
                """, relativeFilePath, length, suffix, abbreviateForDisplay(content));
    }

    @Tool(name = ToolNames.WRITE_FILE, description = "写入完整文件内容到指定相对路径；如果文件已存在会覆盖原文件")
    public String writeFile(
            @ToolParam(description = "文件的相对路径，例如 src/pages/HomePage.vue")
            String relativeFilePath,
            @ToolParam(description = "要写入文件的完整内容，不要包含 Markdown 代码块标记")
            String content,
            ToolContext toolContext
    ) {
        return projectFileOperator.writeFile(relativeFilePath, content, toolContext);
    }
}
