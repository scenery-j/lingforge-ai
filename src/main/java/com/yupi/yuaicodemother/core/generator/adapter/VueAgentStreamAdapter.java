package com.yupi.yuaicodemother.core.generator.adapter;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import com.yupi.yuaicodemother.ai.tools.ToolDisplayService;
import com.yupi.yuaicodemother.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
public class VueAgentStreamAdapter {

    private static final int STREAM_TOOL_ARGUMENT_PREVIEW_LIMIT = 240;

    private final ToolDisplayService toolDisplayService;

    public VueAgentStreamAdapter(ToolDisplayService toolDisplayService) {
        this.toolDisplayService = toolDisplayService;
    }

    public Flux<String> adapt(Flux<NodeOutput> nodeOutputs) {
        return adaptEvents(nodeOutputs, null, null)
                .map(WorkflowStreamEvent::displayText)
                .filter(StrUtil::isNotBlank);
    }

    public Flux<WorkflowStreamEvent> adaptEvents(Flux<NodeOutput> nodeOutputs, Long appId, String codeGenType) {
        VueProjectStreamState streamState = new VueProjectStreamState();
        return nodeOutputs
                // START/END 只是图运行边界，不需要透传给前端。
                .filter(output -> !output.isSTART() && !output.isEND())
                // 保证子流的顺序性， 和 flatMap 一样的都是 1:N 产生多个元素， 但是 concatMap 会保证顺序， 需要等一个元素转化完子流发送完毕之后，才会处理下一个元素转化， flatMap 是同时处理多个元素转换，转换之后的元素顺序是乱序的
                .concatMap(output -> toStreamMessages(output, streamState, appId, codeGenType))
                .filter(event -> event != null && StrUtil.isNotBlank(event.displayText()));
    }

    private Flux<WorkflowStreamEvent> toStreamMessages(NodeOutput output,
                                                       VueProjectStreamState streamState,
                                                       Long appId,
                                                       String codeGenType) {
        Message streamingMessage = extractStreamingMessage(output);
        if (streamingMessage != null) {
            return toStreamMessage(streamingMessage, streamState, true, appId, codeGenType, output.node());
        }
        // 部分节点不会以 StreamingOutput 形式返回，而是把消息列表放在 state.messages 中。
        Object messagesValue = output.state() == null ? null : output.state().data().get("messages");
        if (messagesValue instanceof Message message) {
            return toStreamMessage(message, streamState, false, appId, codeGenType, output.node());
        }
        if (messagesValue instanceof Collection<?> messages) {
            return Flux.fromIterable(messages)
                    .filter(Message.class::isInstance)
                    .map(Message.class::cast)
                    .concatMap(message -> toStreamMessage(message, streamState, false, appId, codeGenType, output.node()));
        }
        return Flux.empty();
    }

    private Message extractStreamingMessage(NodeOutput output) {
        if (output instanceof StreamingOutput<?> streamingOutput) {
            return streamingOutput.message();
        }
        return null;
    }

    private Flux<WorkflowStreamEvent> toStreamMessage(Message message,
                                                      VueProjectStreamState streamState,
                                                      boolean streaming,
                                                      Long appId,
                                                      String codeGenType,
                                                      String node) {
        // 工具调用请求
        if (message instanceof AssistantMessage assistantMessage) {
            List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();
            // 如果有工具调用，则只展示工具调用，不展示文本。
            if (!toolCalls.isEmpty()) {
                return Flux.fromIterable(toolCalls)
                        .filter(Objects::nonNull)
                        .filter(toolCall -> toolDisplayService.isDisplayableTool(toolCall.name()))
                        .concatMap(toolCall -> toToolRequestEvents(toolCall, streamState, appId, codeGenType, node));
            }
            return toAssistantText(assistantMessage, streamState, streaming, node);
        }
        // 工具调用工结果
        if (message instanceof ToolResponseMessage toolResponseMessage) {
            return Flux.fromIterable(toolResponseMessage.getResponses())
                    .filter(Objects::nonNull)
                    .filter(toolResponse -> toolDisplayService.isDisplayableTool(toolResponse.name()))
                    .filter(toolResponse -> streamState.seenToolResponseIds.add(toolResponse.id()))
                    .map(toolResponse -> toToolResponseEvent(toolResponse, streamState, appId, codeGenType, node));
        }
        return Flux.empty();
    }

    private Flux<WorkflowStreamEvent> toAssistantText(AssistantMessage assistantMessage,
                                                      VueProjectStreamState streamState,
                                                      boolean streaming,
                                                      String node) {
        String text = assistantMessage.getText();
        if (StrUtil.isBlank(text)) {
            return Flux.empty();
        }
        if (streaming) {
            streamState.hasStreamingText = true;
            return Flux.just(WorkflowStreamEvent.text(node, text));
        }
        // 如果已经收到增量文本，最终 state 里可能再次出现完整文本；这里去重避免前端重复显示。
        if (!streamState.hasStreamingText && streamState.seenAssistantTexts.add(text)) {
            log.debug("接收非流式完整文本，length={}", text.length());
            return Flux.just(WorkflowStreamEvent.text(node, text));
        }
        log.debug("忽略重复完整文本，length={}", text.length());
        return Flux.empty();
    }

    /**
     * 拿到工具调用请求，然后决定打印选择工具信息
     *
     * @param toolCall
     * @param streamState
     * @return
     */
    private WorkflowStreamEvent toToolRequestEvent(AssistantMessage.ToolCall toolCall,
                                                   VueProjectStreamState streamState,
                                                   Long appId,
                                                   String codeGenType,
                                                   String node) {
        log.debug("接收工具调用请求，toolId={}, toolName={}", toolCall.id(), toolCall.name());
        return WorkflowStreamEvent.fileOperation(
                appId,
                codeGenType,
                node,
                toolDisplayService.formatToolRequest(toolCall),
                Map.of(
                        "phase", "request",
                        "id", toolCall.id(),
                        "name", toolCall.name(),
                        "arguments", StrUtil.blankToDefault(toolCall.arguments(), "{}")
                ),
                false
        );
    }

    private Flux<WorkflowStreamEvent> toToolRequestEvents(AssistantMessage.ToolCall toolCall,
                                                          VueProjectStreamState streamState,
                                                          Long appId,
                                                          String codeGenType,
                                                          String node) {
        String currentArguments = StrUtil.blankToDefault(toolCall.arguments(), "{}");
        String previousArguments = streamState.toolArguments.put(toolCall.id(), currentArguments);
        WorkflowStreamEvent requestEvent = null;
        if (streamState.seenToolRequestIds.add(toolCall.id())) {
            requestEvent = toToolRequestEvent(toolCall, streamState, appId, codeGenType, node);
        }
        WorkflowStreamEvent chunkEvent = toToolArgumentChunkEvent(toolCall, previousArguments, currentArguments, appId, codeGenType, node);
        if (requestEvent != null && chunkEvent != null) {
            return Flux.just(requestEvent, chunkEvent);
        }
        if (requestEvent != null) {
            return Flux.just(requestEvent);
        }
        if (chunkEvent != null) {
            return Flux.just(chunkEvent);
        }
        return Flux.empty();
    }

    private WorkflowStreamEvent toToolArgumentChunkEvent(AssistantMessage.ToolCall toolCall,
                                                         String previousArguments,
                                                         String currentArguments,
                                                         Long appId,
                                                         String codeGenType,
                                                         String node) {
        if (StrUtil.isBlank(currentArguments)) {
            return null;
        }
        String delta = resolveToolArgumentDelta(previousArguments, currentArguments);
        if (StrUtil.isBlank(delta)) {
            return null;
        }
        return WorkflowStreamEvent.fileOperation(
                appId,
                codeGenType,
                node,
                "",
                Map.of(
                        "phase", "request_chunk",
                        "id", toolCall.id(),
                        "name", toolCall.name(),
                        "arguments", currentArguments,
                        "delta", delta,
                        "preview", StrUtil.maxLength(currentArguments, STREAM_TOOL_ARGUMENT_PREVIEW_LIMIT)
                ),
                false
        );
    }

    private String resolveToolArgumentDelta(String previousArguments, String currentArguments) {
        if (StrUtil.isBlank(previousArguments)) {
            return currentArguments;
        }
        if (currentArguments.equals(previousArguments)) {
            return "";
        }
        if (currentArguments.startsWith(previousArguments)) {
            return currentArguments.substring(previousArguments.length());
        }
        return currentArguments;
    }

    /**
     * 拿到工具调用结果，然后根据工具自身展示工具执行信息
     *
     * @param toolResponse
     * @param streamState
     * @return
     */
    private WorkflowStreamEvent toToolResponseEvent(ToolResponseMessage.ToolResponse toolResponse,
                                                    VueProjectStreamState streamState,
                                                    Long appId,
                                                    String codeGenType,
                                                    String node) {
        String arguments = streamState.toolArguments.getOrDefault(toolResponse.id(), "{}");
        log.debug("接收工具调用响应，toolId={}, toolName={}, resultLength={}",
                toolResponse.id(), toolResponse.name(),
                toolResponse.responseData() == null ? 0 : toolResponse.responseData().length());
        return WorkflowStreamEvent.fileOperation(
                appId,
                codeGenType,
                node,
                toolDisplayService.formatToolResponse(toolResponse, arguments),
                Map.of(
                        "phase", "executed",
                        "id", toolResponse.id(),
                        "name", toolResponse.name(),
                        "arguments", arguments,
                        "result", StrUtil.blankToDefault(toolResponse.responseData(), "")
                )
        );
    }

    private static class VueProjectStreamState {
        private final Map<String, String> toolArguments = new HashMap<>();
        private final Set<String> seenToolRequestIds = new HashSet<>();
        private final Set<String> seenToolResponseIds = new HashSet<>();
        private final Set<String> seenAssistantTexts = new HashSet<>();
        private boolean hasStreamingText = false;
    }
}
