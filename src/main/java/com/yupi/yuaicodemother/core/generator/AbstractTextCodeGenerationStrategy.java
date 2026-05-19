package com.yupi.yuaicodemother.core.generator;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.yupi.yuaicodemother.ai.tools.ToolContextUtils;
import com.yupi.yuaicodemother.core.parser.CodeParserExecutor;
import com.yupi.yuaicodemother.core.saver.CodeFileSaverExecutor;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;

import java.io.File;

/**
 * HTML / 多文件文本类代码生成策略模板。
 * 都是让 agent 直接以字符串的方式返回所有的文件信息然后在解析字符串里面的文件
 *
 *  //
 */
@Slf4j
public abstract class AbstractTextCodeGenerationStrategy implements CodeGenerationStrategy {

    private final ReactAgent agent;
    private final CodeGenTypeEnum codeGenType;

    protected AbstractTextCodeGenerationStrategy(ReactAgent agent, CodeGenTypeEnum codeGenType) {
        this.agent = agent;
        this.codeGenType = codeGenType;
    }

    @Override
    public CodeGenTypeEnum getCodeGenType() {
        return codeGenType;
    }

    @Override
    public File generateAndSaveCode(String userMessage, Long appId) {
        String completeCode = generateCodeText(userMessage, appId);
        Object parsedResult = CodeParserExecutor.executeParser(completeCode, codeGenType);
        return CodeFileSaverExecutor.executeSaver(parsedResult, codeGenType, appId);
    }

    @Override
    public Flux<String> generateAndSaveCodeStream(String userMessage, Long appId) {
        StringBuilder codeBuilder = new StringBuilder();
        return streamText(userMessage, appId)
                .doOnNext(codeBuilder::append)
                .doOnComplete(() -> saveGeneratedCode(codeBuilder.toString(), appId));
    }

    private String generateCodeText(String userMessage, Long appId) {
        try {
            AssistantMessage response = agent.call(userMessage, buildConfig(appId));
            return response == null ? "" : response.getText();
        } catch (GraphRunnerException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage());
        }
    }

    private Flux<String> streamText(String userMessage, Long appId) {
        try {
            return agent.streamMessages(userMessage, buildConfig(appId))
                    .map(Message::getText)
                    .filter(StrUtil::isNotBlank);
        } catch (GraphRunnerException e) {
            return Flux.error(new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage()));
        }
    }

    private void saveGeneratedCode(String completeCode, Long appId) {
        try {
            Object parsedResult = CodeParserExecutor.executeParser(completeCode, codeGenType);
            File saveDir = CodeFileSaverExecutor.executeSaver(parsedResult, codeGenType, appId);
            log.info("保存成功，目录为：{}", saveDir.getAbsolutePath());
        } catch (Exception e) {
            log.error("保存失败: {}", e.getMessage(), e);
        }
    }

    private RunnableConfig buildConfig(Long appId) {
        if (appId == null || appId <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        }
        return RunnableConfig.builder()
                .threadId("app:" + appId + ":" + codeGenType.getValue())
                .addMetadata(ToolContextUtils.APP_ID_KEY, appId)
                .build();
    }
}
