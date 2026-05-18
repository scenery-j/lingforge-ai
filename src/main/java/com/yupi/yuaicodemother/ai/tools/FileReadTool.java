package com.yupi.yuaicodemother.ai.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 文件读取工具
 * 支持 AI 通过工具调用的方式读取文件内容
 */
@Component
public class FileReadTool {

    private final ProjectFileOperator projectFileOperator;

    public FileReadTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Tool(name = ToolNames.READ_FILE, description = "读取指定相对路径的文件内容")
    public String readFile(
            @ToolParam(description = "文件的相对路径")
            String relativeFilePath,
            ToolContext toolContext
    ) {
        return projectFileOperator.readFile(relativeFilePath, toolContext);
    }
}
