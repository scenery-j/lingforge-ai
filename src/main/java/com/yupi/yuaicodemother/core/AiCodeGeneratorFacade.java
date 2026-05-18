package com.yupi.yuaicodemother.core;

import com.yupi.yuaicodemother.core.generator.CodeGenerationStrategy;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.File;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * AI 代码生成门面类，组合代码生成和保存功能。
 */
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
     * 统一入口：根据类型生成并保存代码。
     */
    public File generateAndSaveCode(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        return getStrategy(codeGenTypeEnum).generateAndSaveCode(userMessage, appId);
    }

    /**
     * 统一入口：根据类型生成并保存代码（流式）。
     */
    public Flux<String> generateAndSaveCodeStream(String userMessage, CodeGenTypeEnum codeGenTypeEnum, Long appId) {
        return getStrategy(codeGenTypeEnum).generateAndSaveCodeStream(userMessage, appId);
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
