package io.github.sceneryj.lingforgeai.core.generator;

import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import reactor.core.publisher.Flux;

import java.io.File;

/**
 * 代码生成策略。
 */
public interface CodeGenerationStrategy {

    /**
     * 支持的代码生成类型。
     */
    CodeGenTypeEnum getCodeGenType();

    /**
     * 生成并保存代码。
     */
    File generateAndSaveCode(String userMessage, Long appId);

    /**
     * 流式生成并保存代码。
     */
    Flux<String> generateAndSaveCodeStream(String userMessage, Long appId);
}
