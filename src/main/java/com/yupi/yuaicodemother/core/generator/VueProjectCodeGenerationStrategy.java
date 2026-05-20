package com.yupi.yuaicodemother.core.generator;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.yupi.yuaicodemother.ai.tools.ToolContextUtils;
import com.yupi.yuaicodemother.core.generator.adapter.VueAgentStreamAdapter;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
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

    public VueProjectCodeGenerationStrategy(@Qualifier("vueProjectAgent") ReactAgent vueProjectAgent,
                                            VueAgentStreamAdapter vueAgentStreamAdapter) {
        this.vueProjectAgent = vueProjectAgent;
        this.vueAgentStreamAdapter = vueAgentStreamAdapter;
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
                .map(com.yupi.yuaicodemother.workflow.WorkflowStreamEvent::displayText)
                .filter(cn.hutool.core.util.StrUtil::isNotBlank);
    }

    public Flux<com.yupi.yuaicodemother.workflow.WorkflowStreamEvent> generateAndSaveCodeEvents(String userMessage, Long appId) {
        log.info("开始流式生成 Vue 工程，appId={}, promptLength={}", appId, userMessage == null ? 0 : userMessage.length());
        try {
            return vueProjectAgent.stream(userMessage, buildConfig(appId))
                    .doOnSubscribe(subscription -> log.debug("Vue ReactAgent 流已订阅，appId={}", appId))
                    .doOnComplete(() -> log.info("Vue ReactAgent 流结束，appId={}", appId))
                    .doOnError(error -> log.warn("Vue ReactAgent 流失败，appId={}, error={}", appId, simplifyAiError(error), error))
                    .onErrorMap(error -> new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + simplifyAiError(error)))
                    .transform(nodeOutputs -> vueAgentStreamAdapter.adaptEvents(nodeOutputs, appId, CodeGenTypeEnum.VUE_PROJECT.getValue()));
        } catch (GraphRunnerException e) {
            log.warn("启动 Vue ReactAgent 流失败，appId={}, error={}", appId, simplifyAiError(e), e);
            return Flux.error(new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + simplifyAiError(e)));
        }
    }

    private RunnableConfig buildConfig(Long appId) {
        if (appId == null || appId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        }
        return RunnableConfig.builder()
                .threadId("app:" + appId + ":" + CodeGenTypeEnum.VUE_PROJECT.getValue())
                .addMetadata(ToolContextUtils.APP_ID_KEY, appId)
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
