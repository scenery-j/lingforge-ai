package com.yupi.yuaicodemother.core.generator.adapter;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import com.yupi.yuaicodemother.ai.tools.ToolDisplayService;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Vue ReactAgent 输出适配器。
 *
 * <p>ReactAgent 的原始输出包含普通 AI 文本、工具请求、工具响应以及图执行节点状态。
 * 前端现有协议只消费文本 chunk，因此这里把框架事件转换成可展示文本，
 * 并保留工具调用的“选择工具/工具调用”展示格式。</p>
 */
@Component
public class VueAgentStreamAdapter {

    private final ToolDisplayService toolDisplayService;

    public VueAgentStreamAdapter(ToolDisplayService toolDisplayService) {
        this.toolDisplayService = toolDisplayService;
    }

    public Flux<String> adapt(Flux<NodeOutput> nodeOutputs) {
        VueProjectStreamState streamState = new VueProjectStreamState();
        return nodeOutputs
                // START/END 只是图运行边界，不需要透传给前端。
                .filter(output -> !output.isSTART() && !output.isEND())
                .concatMap(output -> toStreamMessages(output, streamState))
                .filter(StrUtil::isNotBlank);
    }

    private Flux<String> toStreamMessages(NodeOutput output, VueProjectStreamState streamState) {
        Message streamingMessage = extractStreamingMessage(output);
        if (streamingMessage != null) {
            return toStreamMessage(streamingMessage, streamState, true);
        }
        // 部分节点不会以 StreamingOutput 形式返回，而是把消息列表放在 state.messages 中。
        Object messagesValue = output.state() == null ? null : output.state().data().get("messages");
        if (messagesValue instanceof Message message) {
            return toStreamMessage(message, streamState, false);
        }
        if (messagesValue instanceof Collection<?> messages) {
            return Flux.fromIterable(messages)
                    .filter(Message.class::isInstance)
                    .map(Message.class::cast)
                    .concatMap(message -> toStreamMessage(message, streamState, false));
        }
        return Flux.empty();
    }

    private Message extractStreamingMessage(NodeOutput output) {
        if (output instanceof StreamingOutput<?> streamingOutput) {
            return streamingOutput.message();
        }
        return null;
    }

    private Flux<String> toStreamMessage(Message message, VueProjectStreamState streamState, boolean streaming) {
        if (message instanceof AssistantMessage assistantMessage) {
            List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();
            if (toolCalls != null && !toolCalls.isEmpty()) {
                return Flux.fromIterable(toolCalls)
                        .filter(Objects::nonNull)
                        .filter(toolCall -> streamState.seenToolRequestIds.add(toolCall.id()))
                        .map(toolCall -> formatToolRequest(toolCall, streamState));
            }
            return toAssistantText(assistantMessage, streamState, streaming);
        }
        if (message instanceof ToolResponseMessage toolResponseMessage) {
            return Flux.fromIterable(toolResponseMessage.getResponses())
                    .filter(Objects::nonNull)
                    .filter(toolResponse -> streamState.seenToolResponseIds.add(toolResponse.id()))
                    .map(toolResponse -> formatToolResponse(toolResponse, streamState));
        }
        return Flux.empty();
    }

    private Flux<String> toAssistantText(AssistantMessage assistantMessage,
                                         VueProjectStreamState streamState,
                                         boolean streaming) {
        String text = assistantMessage.getText();
        if (StrUtil.isBlank(text)) {
            return Flux.empty();
        }
        if (streaming) {
            streamState.hasStreamingText = true;
            return Flux.just(text);
        }
        // 如果已经收到增量文本，最终 state 里可能再次出现完整文本；这里去重避免前端重复显示。
        if (!streamState.hasStreamingText && streamState.seenAssistantTexts.add(text)) {
            return Flux.just(text);
        }
        return Flux.empty();
    }

    private String formatToolRequest(AssistantMessage.ToolCall toolCall, VueProjectStreamState streamState) {
        // Spring AI 的 ToolResponse 只带响应 id，不带原始参数；这里先按 id 暂存参数供后续展示。
        streamState.toolArguments.put(toolCall.id(), toolCall.arguments());
        return toolDisplayService.formatToolRequest(toolCall);
    }

    private String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse,
                                      VueProjectStreamState streamState) {
        String arguments = streamState.toolArguments.getOrDefault(toolResponse.id(), "{}");
        return toolDisplayService.formatToolResponse(toolResponse, arguments);
    }

    private static class VueProjectStreamState {
        private final Map<String, String> toolArguments = new HashMap<>();
        private final Set<String> seenToolRequestIds = new HashSet<>();
        private final Set<String> seenToolResponseIds = new HashSet<>();
        private final Set<String> seenAssistantTexts = new HashSet<>();
        private boolean hasStreamingText = false;
    }
}
