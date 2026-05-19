package com.yupi.yuaicodemother.ai.tools;

import cn.hutool.json.JSONObject;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 文件修改工具
 * 支持 AI 通过工具调用的方式修改文件内容
 */
@Order(20)
@Component
public class FileModifyTool implements VueProjectTool {

    private final ProjectFileOperator projectFileOperator;

    public FileModifyTool(ProjectFileOperator projectFileOperator) {
        this.projectFileOperator = projectFileOperator;
    }

    @Override
    public String toolName() {
        return ToolNames.MODIFY_FILE;
    }

    @Override
    public String displayName() {
        return "修改文件";
    }

    @Override
    public String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, JSONObject arguments) {
        String relativeFilePath = arguments.getStr("relativeFilePath");
        String oldContent = arguments.getStr("oldContent");
        String newContent = arguments.getStr("newContent");
        int oldLength = oldContent == null ? 0 : oldContent.length();
        int newLength = newContent == null ? 0 : newContent.length();
        return String.format("""
                [工具调用] 修改文件 %s
                替换前长度：%d 字符
                替换后长度：%d 字符

                替换前：
                ```
                %s
                ```

                替换后：
                ```
                %s
                ```
                """, relativeFilePath, oldLength, newLength,
                abbreviateForDisplay(oldContent), abbreviateForDisplay(newContent));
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
