package com.yupi.yuaicodemother.ai.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 文件删除工具
 * 支持 AI 通过工具调用的方式删除文件
 */
@Component
public class FileDeleteTool {

    private final ProjectFileOperator projectFileOperator;

    public FileDeleteTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Tool(name = ToolNames.DELETE_FILE, description = "删除指定相对路径的文件")
    public String deleteFile(
            @ToolParam(description = "文件的相对路径")
            String relativeFilePath,
            ToolContext toolContext
    ) {
        return projectFileOperator.deleteFile(relativeFilePath, toolContext);
    }
}
