package com.yupi.yuaicodemother.core.generator;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * 多文件代码生成策略。
 */
@Component
public class MultiFileCodeGenerationStrategy extends AbstractTextCodeGenerationStrategy {

    public MultiFileCodeGenerationStrategy(@Qualifier("multiFileAgent") ReactAgent multiFileAgent) {
        super(multiFileAgent, CodeGenTypeEnum.MULTI_FILE);
    }
}
