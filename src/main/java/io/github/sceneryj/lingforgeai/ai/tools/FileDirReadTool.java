package io.github.sceneryj.lingforgeai.ai.tools;

import cn.hutool.json.JSONObject;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 文件目录读取工具
 * 使用 Hutool 简化文件操作
 */
@Order(50)
@Component
public class FileDirReadTool implements VueProjectTool {

    private final ProjectFileOperator projectFileOperator;

    public FileDirReadTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Override
    public String toolName() {
        return ToolNames.READ_DIR;
    }

    @Override
    public String displayName() {
        return "读取目录";
    }

    @Override
    public String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, JSONObject arguments) {
        return formatSinglePath(blankToRootDir(arguments.getStr("relativeDirPath")));
    }

    @Tool(name = ToolNames.READ_DIR, description = "读取目录结构，获取指定目录下的所有文件和子目录信息")
    public String readDir(
            @ToolParam(description = "目录的相对路径，为空则读取整个项目结构", required = false)
            String relativeDirPath,
            ToolContext toolContext
    ) {
        return projectFileOperator.readDir(relativeDirPath, toolContext);
    }
}
