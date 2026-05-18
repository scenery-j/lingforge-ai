package com.yupi.yuaicodemother.ai.tools;

import cn.hutool.json.JSONObject;

/**
 * 工具前端展示格式化器。
 */
public interface ToolDisplayFormatter {

    int MAX_DISPLAY_CONTENT_LENGTH = 1200;

    /**
     * 获取工具英文名称。
     */
    String getToolName();

    /**
     * 获取工具中文显示名称。
     */
    String getDisplayName();

    /**
     * 生成工具请求时的前端展示内容。
     */
    default String generateToolRequestResponse() {
        return String.format("\n\n[选择工具] %s\n\n", getDisplayName());
    }

    /**
     * 生成工具执行完成后的前端展示内容。
     */
    String generateToolExecutedResult(JSONObject arguments);

    default String abbreviateForDisplay(String content) {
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
