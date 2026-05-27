package io.github.sceneryj.lingforgeai.core;

import io.github.sceneryj.lingforgeai.core.generator.CodeGenerationStrategy;
import io.github.sceneryj.lingforgeai.core.generator.VueProjectCodeGenerationStrategy;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * AI 代码生成门面类，组合代码生成和保存功能。
 */
@Slf4j
@Service
public class AiCodeGeneratorFacade {

    private final Map<CodeGenTypeEnum, CodeGenerationStrategy> strategyMap;

    public AiCodeGeneratorFacade(List<CodeGenerationStrategy> strategies) {
        this.strategyMap = new EnumMap<>(CodeGenTypeEnum.class);
        for (CodeGenerationStrategy strategy : strategies) {
            strategyMap.put(strategy.getCodeGenType(), strategy);
        }
    }

    /**
     * 统一入口：根据类型生成并保存代码（流式）。
     */
    public Flux<String> generateAndSaveCodeStream(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        log.info("准备分发 AI 代码生成任务，appId={}, codeGenType={}, promptLength={}",
                appId, codeGenTypeEnum == null ? null : codeGenTypeEnum.getValue(),
                userMessage == null ? 0 : userMessage.length());
        return getStrategy(codeGenTypeEnum).generateAndSaveCodeStream(userMessage, appId);
    }

    public Flux<WorkflowStreamEvent> generateAndSaveCodeEventStream(String userMessage,
                                                                    CodeGenTypeEnum codeGenTypeEnum,
                                                                    Long appId) {
        return generateAndSaveCodeEventStream(userMessage, codeGenTypeEnum, appId, false);
    }

    public Flux<WorkflowStreamEvent> generateAndSaveCodeEventStream(String userMessage,
                                                                    CodeGenTypeEnum codeGenTypeEnum,
                                                                    Long appId,
                                                                    boolean incrementalMode) {
        CodeGenerationStrategy strategy = getStrategy(codeGenTypeEnum);
        if (strategy instanceof VueProjectCodeGenerationStrategy vueStrategy) {
            return vueStrategy.generateAndSaveCodeEvents(userMessage, appId, incrementalMode);
        }
        return strategy.generateAndSaveCodeStream(userMessage, appId)
                .map(chunk -> WorkflowStreamEvent.text("react_agent_generate", chunk)
                        .withRuntimeDefaults(appId, codeGenTypeEnum.getValue(), "react_agent_generate"));
    }

    private CodeGenerationStrategy getStrategy(CodeGenTypeEnum codeGenTypeEnum) {
        if (codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "生成类型不能为空");
        }
        CodeGenerationStrategy strategy = strategyMap.get(codeGenTypeEnum);
        if (strategy == null) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "不支持的代码生成类型: " + codeGenTypeEnum.getValue());
        }
        return strategy;
    }
}
