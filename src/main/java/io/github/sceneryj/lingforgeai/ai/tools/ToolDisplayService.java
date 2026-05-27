package io.github.sceneryj.lingforgeai.ai.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 工具前端展示服务。
 *
 * <p>这里只负责按工具名分发展示逻辑；具体工具响应如何展示由各个 VueProjectTool 自己决定。</p>
 */
@Slf4j
@Service
public class ToolDisplayService {

    private final Map<String, VueProjectTool> toolMap;

    public ToolDisplayService(List<VueProjectTool> vueProjectTools) {
        this.toolMap = vueProjectTools.stream()
                .filter(VueProjectTool::displayable)
                .collect(Collectors.toUnmodifiableMap(VueProjectTool::toolName, Function.identity()));
    }

    public boolean isDisplayableTool(String toolName) {
        return toolMap.containsKey(toolName);
    }

    public String formatToolRequest(AssistantMessage.ToolCall toolCall) {
        return String.format("\n\n[选择工具] %s\n\n", getDisplayName(toolCall.name()));
    }

    public String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, String arguments) {
        if (!isDisplayableTool(toolResponse.name())) {
            log.debug("忽略内部工具展示，toolName={}, toolResponseId={}", toolResponse.name(), toolResponse.id());
            return "";
        }
        JSONObject args;
        try {
            args = JSONUtil.parseObj(StrUtil.blankToDefault(arguments, "{}"));
        } catch (Exception e) {
            log.warn("工具参数解析失败，toolName={}, toolResponseId={}", toolResponse.name(), toolResponse.id(), e);
            return "";
        }
        VueProjectTool tool = toolMap.get(toolResponse.name());
        return "\n\n" + tool.formatToolResponse(toolResponse, args) + "\n\n";
    }

    private String getDisplayName(String toolName) {
        VueProjectTool tool = toolMap.get(toolName);
        return tool == null ? toolName : tool.displayName();
    }
}
