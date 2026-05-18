package com.yupi.yuaicodemother.core;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import com.yupi.yuaicodemother.ai.tools.ToolDisplayFormatter;
import com.yupi.yuaicodemother.ai.tools.ToolContextUtils;
import com.yupi.yuaicodemother.ai.tools.ToolManager;
import com.yupi.yuaicodemother.core.parser.CodeParserExecutor;
import com.yupi.yuaicodemother.core.saver.CodeFileSaverExecutor;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.File;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * AI 代码生成门面类，组合代码生成和保存功能。
 */
@Service
@Slf4j
public class AiCodeGeneratorFacade {

    @Resource
    @Qualifier("htmlAgent")
    private ReactAgent htmlAgent;

    @Resource
    @Qualifier("multiFileAgent")
    private ReactAgent multiFileAgent;

    @Resource
    @Qualifier("vueProjectAgent")
    private ReactAgent vueProjectAgent;

    @Resource
    private ToolManager toolManager;

    /**
     * 统一入口：根据类型生成并保存代码。
     */
    public File generateAndSaveCode(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        String completeCode = generateCodeText(userMessage, codeGenTypeEnum, appId);
        Object parsedResult = CodeParserExecutor.executeParser(completeCode, codeGenTypeEnum);
        return CodeFileSaverExecutor.executeSaver(parsedResult, codeGenTypeEnum, appId);
    }

    /**
     * 统一入口：根据类型生成并保存代码（流式）。
     */
    public Flux<String> generateAndSaveCodeStream(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        validateCodeGenType(codeGenTypeEnum);
        return switch (codeGenTypeEnum) {
            case HTML, MULTI_FILE -> {
                ReactAgent agent = getAgentByType(codeGenTypeEnum);
                Flux<String> codeStream = streamMessages(agent, userMessage, buildConfig(appId, codeGenTypeEnum));
                yield processCodeStream(codeStream, codeGenTypeEnum, appId);
            }
            case VUE_PROJECT -> processVueProjectStream(userMessage, appId);
        };
    }

    private String generateCodeText(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        validateCodeGenType(codeGenTypeEnum);
        if (codeGenTypeEnum == CodeGenTypeEnum.VUE_PROJECT) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Vue 工程模式仅支持流式生成");
        }
        ReactAgent agent = getAgentByType(codeGenTypeEnum);
        AssistantMessage response;
        try {
            response = agent.call(userMessage, buildConfig(appId, codeGenTypeEnum));
        } catch (GraphRunnerException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage());
        }
        return response == null ? "" : response.getText();
    }

    private Flux<String> processVueProjectStream(String userMessage, Long appId) {
        VueProjectStreamState streamState = new VueProjectStreamState();
        return streamNodeOutputs(vueProjectAgent, userMessage, buildConfig(appId, CodeGenTypeEnum.VUE_PROJECT))
                .filter(output -> !output.isSTART() && !output.isEND())
                .concatMap(output -> toVueProjectStreamMessages(output, streamState))
                .filter(StrUtil::isNotBlank);
    }

    private Flux<String> streamMessages(ReactAgent agent, String userMessage, RunnableConfig config) {
        try {
            return agent.streamMessages(userMessage, config)
                    .map(Message::getText)
                    .filter(StrUtil::isNotBlank);
        } catch (GraphRunnerException e) {
            return Flux.error(new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage()));
        }
    }

    private Flux<NodeOutput> streamNodeOutputs(ReactAgent agent, String userMessage, RunnableConfig config) {
        try {
            return agent.stream(userMessage, config);
        } catch (GraphRunnerException e) {
            return Flux.error(new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage()));
        }
    }

    private Flux<String> toVueProjectStreamMessages(NodeOutput output, VueProjectStreamState streamState) {
        Message streamingMessage = extractStreamingMessage(output);
        if (streamingMessage != null) {
            return toVueProjectMessage(streamingMessage, streamState, true);
        }
        Object messagesValue = output.state() == null ? null : output.state().data().get("messages");
        if (messagesValue instanceof Message message) {
            return toVueProjectMessage(message, streamState, false);
        }
        if (messagesValue instanceof Collection<?> messages) {
            return Flux.fromIterable(messages)
                    .filter(Message.class::isInstance)
                    .map(Message.class::cast)
                    .concatMap(message -> toVueProjectMessage(message, streamState, false));
        }
        return Flux.empty();
    }

    private Message extractStreamingMessage(NodeOutput output) {
        if (output instanceof StreamingOutput<?> streamingOutput) {
            return streamingOutput.message();
        }
        return null;
    }

    private Flux<String> toVueProjectMessage(Message message, VueProjectStreamState streamState, boolean streaming) {
        if (message instanceof AssistantMessage assistantMessage) {
            List<AssistantMessage.ToolCall> toolCalls = assistantMessage.getToolCalls();
            if (toolCalls != null && !toolCalls.isEmpty()) {
                return Flux.fromIterable(toolCalls)
                        .filter(Objects::nonNull)
                        .filter(toolCall -> streamState.seenToolRequestIds.add(toolCall.id()))
                        .map(toolCall -> formatToolRequest(toolCall, streamState));
            }
            String text = assistantMessage.getText();
            if (StrUtil.isBlank(text)) {
                return Flux.empty();
            }
            if (streaming) {
                streamState.hasStreamingText = true;
                return Flux.just(text);
            }
            if (!streamState.hasStreamingText && streamState.seenAssistantTexts.add(text)) {
                return Flux.just(text);
            }
            return Flux.empty();
        }
        if (message instanceof ToolResponseMessage toolResponseMessage) {
            return Flux.fromIterable(toolResponseMessage.getResponses())
                    .filter(Objects::nonNull)
                    .filter(toolResponse -> streamState.seenToolResponseIds.add(toolResponse.id()))
                    .map(toolResponse -> formatToolResponse(toolResponse, streamState));
        }
        return Flux.empty();
    }

    private String formatToolRequest(AssistantMessage.ToolCall toolCall, VueProjectStreamState streamState) {
        streamState.toolArguments.put(toolCall.id(), toolCall.arguments());
        ToolDisplayFormatter tool = toolManager.getTool(toolCall.name());
        if (tool == null) {
            return String.format("\n\n[选择工具] %s\n\n", toolCall.name());
        }
        return tool.generateToolRequestResponse();
    }

    private String formatToolResponse(ToolResponseMessage.ToolResponse toolResponse, VueProjectStreamState streamState) {
        ToolDisplayFormatter tool = toolManager.getTool(toolResponse.name());
        if (tool == null) {
            return String.format("\n\n[工具调用] %s\n\n", toolResponse.name());
        }
        String arguments = streamState.toolArguments.getOrDefault(toolResponse.id(), "{}");
        String result;
        try {
            result = tool.generateToolExecutedResult(JSONUtil.parseObj(arguments));
        } catch (Exception e) {
            log.warn("工具展示内容生成失败，toolName={}, toolResponseId={}", toolResponse.name(), toolResponse.id(), e);
            result = String.format("[工具调用] %s\n%s", toolResponse.name(), toolResponse.responseData());
        }
        return String.format("\n\n%s\n\n", result);
    }

    private Flux<String> processCodeStream(Flux<String> codeStream, CodeGenTypeEnum codeGenType, Long appId) {
        StringBuilder codeBuilder = new StringBuilder();
        return codeStream.doOnNext(codeBuilder::append)
                .doOnComplete(() -> {
                    try {
                        Object parsedResult = CodeParserExecutor.executeParser(codeBuilder.toString(), codeGenType);
                        File saveDir = CodeFileSaverExecutor.executeSaver(parsedResult, codeGenType, appId);
                        log.info("保存成功，目录为：{}", saveDir.getAbsolutePath());
                    } catch (Exception e) {
                        log.error("保存失败: {}", e.getMessage(), e);
                    }
                });
    }

    private RunnableConfig buildConfig(Long appId, CodeGenTypeEnum codeGenTypeEnum) {
        if (appId == null || appId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        }
        return RunnableConfig.builder()
                .threadId("app:" + appId + ":" + codeGenTypeEnum.getValue())
                .addMetadata(ToolContextUtils.APP_ID_KEY, appId)
                .build();
    }

    private ReactAgent getAgentByType(CodeGenTypeEnum codeGenTypeEnum) {
        return switch (codeGenTypeEnum) {
            case HTML -> htmlAgent;
            case MULTI_FILE -> multiFileAgent;
            case VUE_PROJECT -> vueProjectAgent;
        };
    }

    private void validateCodeGenType(CodeGenTypeEnum codeGenTypeEnum) {
        if (codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "生成类型不能为空");
        }
    }

    private static class VueProjectStreamState {
        private final Map<String, String> toolArguments = new HashMap<>();
        private final Set<String> seenToolRequestIds = new HashSet<>();
        private final Set<String> seenToolResponseIds = new HashSet<>();
        private final Set<String> seenAssistantTexts = new HashSet<>();
        private boolean hasStreamingText = false;
    }
}
