package com.yupi.yuaicodemother.core.generator;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/**
 * HTML 代码生成策略。
 */
@Component
public class HtmlCodeGenerationStrategy extends AbstractTextCodeGenerationStrategy {

    public HtmlCodeGenerationStrategy(@Qualifier("htmlAgent") ReactAgent htmlAgent) {
        super(htmlAgent, CodeGenTypeEnum.HTML);
    }
}
