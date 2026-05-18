package com.yupi.yuaicodemother.ai.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 文件修改工具
 * 支持 AI 通过工具调用的方式修改文件内容
 */
@Component
public class FileModifyTool {

    private final ProjectFileOperator projectFileOperator;

    public FileModifyTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Tool(name = ToolNames.MODIFY_FILE, description = "修改文件内容，用新内容替换指定的旧内容；适合局部修改，重写完整文件请使用 writeFile")
    public String modifyFile(
            @ToolParam(description = "文件的相对路径")
            String relativeFilePath,
            @ToolParam(description = "要替换的旧内容")
            String oldContent,
            @ToolParam(description = "替换后的新内容")
            String newContent,
            ToolContext toolContext
    ) {
        return projectFileOperator.modifyFile(relativeFilePath, oldContent, newContent, toolContext);
    }
}
