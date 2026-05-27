package io.github.sceneryj.lingforgeai.ai.tools;

import cn.hutool.json.JSONObject;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 文件范围读取工具，用于可视化修改时读取 data-loc 附近源码。
 */
@Order(35)
@Component
public class FileReadRangeTool implements VueProjectTool {

    private final ProjectFileOperator projectFileOperator;

    public FileReadRangeTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Override
    public String toolName() {
        return ToolNames.READ_FILE_RANGE;
    }

    @Override
    public String displayName() {
        return "读取文件范围";
    }

    @Override
    public boolean displayable() {
        return false;
    }

    @Override
    public String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, JSONObject arguments) {
        return "";
    }

    @Tool(name = ToolNames.READ_FILE_RANGE, description = "读取指定相对路径文件的行号范围；适合根据 data-loc 查看附近源码")
    public String readFileRange(
            @ToolParam(description = "文件的相对路径")
            String relativeFilePath,
            @ToolParam(description = "起始行号，从 1 开始")
            Integer startLine,
            @ToolParam(description = "结束行号，从 1 开始")
            Integer endLine,
            ToolContext toolContext
    ) {
        return projectFileOperator.readFileRange(relativeFilePath, startLine, endLine, toolContext);
    }
}
