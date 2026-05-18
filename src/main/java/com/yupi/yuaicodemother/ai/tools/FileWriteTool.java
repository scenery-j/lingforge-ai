package com.yupi.yuaicodemother.ai.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 文件写入工具
 * 支持 AI 通过工具调用的方式写入文件
 */
@Component
public class FileWriteTool {

    private final ProjectFileOperator projectFileOperator;

    public FileWriteTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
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
