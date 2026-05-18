package com.yupi.yuaicodemother.ai.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * 工具前端展示服务。
 */
@Slf4j
@Service
public class ToolDisplayService {

    private static final int MAX_DISPLAY_CONTENT_LENGTH = 1200;

    private static final Map<String, String> DISPLAY_NAMES = Map.of(
            ToolNames.WRITE_FILE, "写入文件",
            ToolNames.MODIFY_FILE, "修改文件",
            ToolNames.READ_FILE, "读取文件",
            ToolNames.DELETE_FILE, "删除文件",
            ToolNames.READ_DIR, "读取目录"
    );

    public String formatToolRequest(AssistantMessage.ToolCall toolCall) {
        return String.format("\n\n[选择工具] %s\n\n", getDisplayName(toolCall.name()));
    }

    public String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, String arguments) {
        JSONObject args;
        try {
            args = JSONUtil.parseObj(StrUtil.blankToDefault(arguments, "{}"));
        } catch (Exception e) {
            log.warn("工具参数解析失败，toolName={}, toolResponseId={}", toolResponse.name(), toolResponse.id(), e);
            return String.format("\n\n[工具调用] %s\n%s\n\n", getDisplayName(toolResponse.name()), toolResponse.responseData());
        }
        return "\n\n" + switch (toolResponse.name()) {
            case ToolNames.WRITE_FILE -> formatWriteFile(args);
            case ToolNames.MODIFY_FILE -> formatModifyFile(args);
            case ToolNames.READ_FILE -> formatSinglePath("读取文件", args.getStr("relativeFilePath"));
            case ToolNames.DELETE_FILE -> formatSinglePath("删除文件", args.getStr("relativeFilePath"));
            case ToolNames.READ_DIR -> formatSinglePath("读取目录", StrUtil.blankToDefault(args.getStr("relativeDirPath"), "根目录"));
            default -> String.format("[工具调用] %s\n%s", getDisplayName(toolResponse.name()), toolResponse.responseData());
        } + "\n\n";
    }

    private String formatWriteFile(JSONObject args) {
        String relativeFilePath = args.getStr("relativeFilePath");
        String suffix = FileUtil.getSuffix(relativeFilePath);
        String content = args.getStr("content");
        int length = content == null ? 0 : content.length();
        return String.format("""
                [工具调用] 写入文件 %s
                内容长度：%d 字符
                ```%s
                %s
                ```
                """, relativeFilePath, length, suffix, abbreviateForDisplay(content));
    }

    private String formatModifyFile(JSONObject args) {
        String relativeFilePath = args.getStr("relativeFilePath");
        String oldContent = args.getStr("oldContent");
        String newContent = args.getStr("newContent");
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

    private String formatSinglePath(String displayName, String path) {
        return String.format("[工具调用] %s %s", displayName, path);
    }

    private String getDisplayName(String toolName) {
        return DISPLAY_NAMES.getOrDefault(toolName, toolName);
    }

    private String abbreviateForDisplay(String content) {
        if (content == null) {
            return "";
        }
        if (content.length() <= MAX_DISPLAY_CONTENT_LENGTH) {
            return content;
        }
        return content.substring(0, MAX_DISPLAY_CONTENT_LENGTH)
                + "\n\n...（内容较长，已省略展示；文件已完整写入磁盘）";
    }
}
