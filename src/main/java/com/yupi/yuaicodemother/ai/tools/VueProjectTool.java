package com.yupi.yuaicodemother.ai.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import org.springframework.ai.chat.messages.ToolResponseMessage;

/**
 * Vue 工程 Agent 工具标记接口。
 *
 * <p>实现该接口的 Spring Bean 会自动挂载到 vueProjectAgent，新增工具时无需修改 AgentConfig。
 * 工具自己的前端展示格式也放在实现类里，避免集中式 switch 随工具增长持续膨胀。</p>
 */
public interface VueProjectTool {

    /**
     * Spring AI 暴露给模型的工具名称，需要和 {@code @Tool(name = ...)} 保持一致。
     */
    String toolName();

    /**
     * 前端展示用工具名称。
     */
    String displayName();

    /**
     * 格式化工具执行结果。
     */
    String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, JSONObject arguments);

    default String formatSinglePath(String path) {
        return String.format("[工具调用] %s %s", displayName(), path);
    }

    default String abbreviateForDisplay(String content) {
        int maxDisplayContentLength = 1200;
        if (content == null) {
            return "";
        }
        if (content.length() <= maxDisplayContentLength) {
            return content;
        }
        return content.substring(0, maxDisplayContentLength)
                + "\n\n...（内容较长，已省略展示；文件已完整写入磁盘）";
    }

    default String blankToRootDir(String path) {
        return StrUtil.blankToDefault(path, "根目录");
    }
}
