package io.github.sceneryj.lingforgeai.ai.tools;

import cn.hutool.json.JSONObject;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 文件删除工具
 * 支持 AI 通过工具调用的方式删除文件
 */
@Order(40)
@Component
public class FileDeleteTool implements VueProjectTool {

    private final ProjectFileOperator projectFileOperator;

    public FileDeleteTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Override
    public String toolName() {
        return ToolNames.DELETE_FILE;
    }

    @Override
    public String displayName() {
        return "删除文件";
    }

    @Override
    public String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, JSONObject arguments) {
        return formatSinglePath(arguments.getStr("relativeFilePath"));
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
