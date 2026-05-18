package com.yupi.yuaicodemother.core.generator;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.yupi.yuaicodemother.ai.tools.ToolContextUtils;
import com.yupi.yuaicodemother.core.generator.adapter.VueAgentStreamAdapter;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.io.File;

/**
 * Vue 工程代码生成策略。
 */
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
        try {
            return vueProjectAgent.stream(userMessage, buildConfig(appId))
                    .transform(vueAgentStreamAdapter::adapt);
        } catch (GraphRunnerException e) {
            return Flux.error(new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage()));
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
}
