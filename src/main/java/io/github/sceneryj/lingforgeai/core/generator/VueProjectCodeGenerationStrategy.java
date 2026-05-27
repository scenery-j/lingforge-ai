package io.github.sceneryj.lingforgeai.core.generator;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import io.github.sceneryj.lingforgeai.ai.tools.ToolContextUtils;
import io.github.sceneryj.lingforgeai.ai.tools.ToolExecutionModeRegistry;
import io.github.sceneryj.lingforgeai.core.generator.adapter.VueAgentStreamAdapter;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;

import java.io.File;

/**
 * Vue 工程代码生成策略。
 */
@Slf4j
@Component
public class VueProjectCodeGenerationStrategy implements CodeGenerationStrategy {

    private final ReactAgent vueProjectAgent;
    private final VueAgentStreamAdapter vueAgentStreamAdapter;
    private final ToolExecutionModeRegistry toolExecutionModeRegistry;

    public VueProjectCodeGenerationStrategy(@Qualifier("vueProjectAgent") ReactAgent vueProjectAgent,
                                            VueAgentStreamAdapter vueAgentStreamAdapter,
                                            ToolExecutionModeRegistry toolExecutionModeRegistry) {
        this.vueProjectAgent = vueProjectAgent;
        this.vueAgentStreamAdapter = vueAgentStreamAdapter;
        this.toolExecutionModeRegistry = toolExecutionModeRegistry;
    }

    @Override
    public CodeGenTypeEnum getCodeGenType() {
        return CodeGenTypeEnum.VUE_PROJECT;
    }

    @Override
    public File generateAndSaveCode(String userMessage, Long appId) {
        throw new BusinessException(ErrorCode.SYSTEM_ERROR, "Vue 工程模式仅支持流式生成");
    }

    @Override
    public Flux<String> generateAndSaveCodeStream(String userMessage, Long appId) {
        return generateAndSaveCodeEvents(userMessage, appId)
                .map(io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent::displayText)
                .filter(cn.hutool.core.util.StrUtil::isNotBlank);
    }

    public Flux<io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent> generateAndSaveCodeEvents(String userMessage,
                                                                                                 Long appId,
                                                                                                 boolean incrementalMode) {
        log.info("开始流式生成 Vue 工程，appId={}, promptLength={}, incrementalMode={}",
                appId, userMessage == null ? 0 : userMessage.length(), incrementalMode);
        try {
            toolExecutionModeRegistry.setIncrementalMode(appId, incrementalMode);
            return vueProjectAgent.stream(userMessage, buildConfig(appId, incrementalMode))
                    .doOnSubscribe(subscription -> log.debug("Vue ReactAgent 流已订阅，appId={}", appId))
                    .doOnComplete(() -> log.info("Vue ReactAgent 流结束，appId={}", appId))
                    .doOnError(error -> log.warn("Vue ReactAgent 流失败，appId={}, error={}", appId, simplifyAiError(error), error))
                    .onErrorMap(error -> new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + simplifyAiError(error)))
                    .transform(nodeOutputs -> vueAgentStreamAdapter.adaptEvents(nodeOutputs, appId, CodeGenTypeEnum.VUE_PROJECT.getValue()))
                    .doFinally(signalType -> toolExecutionModeRegistry.clear(appId));
        } catch (GraphRunnerException e) {
            toolExecutionModeRegistry.clear(appId);
            log.warn("启动 Vue ReactAgent 流失败，appId={}, error={}", appId, simplifyAiError(e), e);
            return Flux.error(new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + simplifyAiError(e)));
        }
    }

    public Flux<io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent> generateAndSaveCodeEvents(String userMessage, Long appId) {
        return generateAndSaveCodeEvents(userMessage, appId, false);
    }

    private RunnableConfig buildConfig(Long appId, boolean incrementalMode) {
        if (appId == null || appId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        }
        return RunnableConfig.builder()
                .threadId("app:" + appId + ":" + CodeGenTypeEnum.VUE_PROJECT.getValue())
                .addMetadata(ToolContextUtils.APP_ID_KEY, appId)
                .addMetadata(ToolContextUtils.INCREMENTAL_MODE_KEY, incrementalMode)
                .build();
    }

    private String simplifyAiError(Throwable error) {
        if (error instanceof WebClientResponseException responseException) {
            String responseBody = responseException.getResponseBodyAsString();
            if (responseBody != null && !responseBody.isBlank()) {
                return responseException.getStatusCode() + " " + responseBody;
            }
        }
        return error.getMessage();
    }
}
