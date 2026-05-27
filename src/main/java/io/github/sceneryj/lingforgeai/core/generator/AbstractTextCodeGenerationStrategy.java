package io.github.sceneryj.lingforgeai.core.generator;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import io.github.sceneryj.lingforgeai.ai.tools.ToolContextUtils;
import io.github.sceneryj.lingforgeai.core.parser.CodeParserExecutor;
import io.github.sceneryj.lingforgeai.core.saver.CodeFileSaverExecutor;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;

import java.io.File;

/**
 * HTML / 多文件文本类代码生成策略模板。
 * 这两类模式都由 Agent 直接返回文本，再由解析器提取文件内容并落盘。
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
        log.info("开始同步生成文本类代码，appId={}, codeGenType={}", appId, codeGenType.getValue());
        String completeCode = generateCodeText(userMessage, appId);
        Object parsedResult = CodeParserExecutor.executeParser(completeCode, codeGenType);
        File saveDir = CodeFileSaverExecutor.executeSaver(parsedResult, codeGenType, appId);
        log.info("同步生成文本类代码完成，appId={}, codeGenType={}, responseLength={}, saveDir={}",
                appId, codeGenType.getValue(), completeCode.length(), saveDir.getAbsolutePath());
        return saveDir;
    }

    @Override
    public Flux<String> generateAndSaveCodeStream(String userMessage, Long appId) {
        StringBuilder codeBuilder = new StringBuilder();
        log.info("开始流式生成文本类代码，appId={}, codeGenType={}, promptLength={}",
                appId, codeGenType.getValue(), userMessage == null ? 0 : userMessage.length());
        return streamText(userMessage, appId)
                .doOnNext(codeBuilder::append)
                .doOnError(error -> log.warn("流式生成文本类代码失败，appId={}, codeGenType={}, receivedLength={}, error={}",
                        appId, codeGenType.getValue(), codeBuilder.length(), error.getMessage(), error))
                .doOnComplete(() -> saveGeneratedCode(codeBuilder.toString(), appId));
    }

    private String generateCodeText(String userMessage, Long appId) {
        try {
            AssistantMessage response = agent.call(userMessage, buildConfig(appId));
            return response == null ? "" : response.getText();
        } catch (GraphRunnerException e) {
            log.warn("同步调用文本类 Agent 失败，appId={}, codeGenType={}, error={}",
                    appId, codeGenType.getValue(), e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage());
        }
    }

    private Flux<String> streamText(String userMessage, Long appId) {
        try {
            return agent.streamMessages(userMessage, buildConfig(appId))
                    .doOnSubscribe(subscription -> log.debug("文本类 Agent 流已订阅，appId={}, codeGenType={}",
                            appId, codeGenType.getValue()))
                    .map(Message::getText)
                    .filter(StrUtil::isNotBlank)
                    .doOnComplete(() -> log.info("文本类 Agent 流结束，appId={}, codeGenType={}",
                            appId, codeGenType.getValue()));
        } catch (GraphRunnerException e) {
            log.warn("启动文本类 Agent 流失败，appId={}, codeGenType={}, error={}",
                    appId, codeGenType.getValue(), e.getMessage(), e);
            return Flux.error(new BusinessException(ErrorCode.SYSTEM_ERROR, "AI 代码生成失败: " + e.getMessage()));
        }
    }

    private void saveGeneratedCode(String completeCode, Long appId) {
        try {
            log.info("开始解析并保存文本类代码，appId={}, codeGenType={}, responseLength={}",
                    appId, codeGenType.getValue(), completeCode.length());
            Object parsedResult = CodeParserExecutor.executeParser(completeCode, codeGenType);
            File saveDir = CodeFileSaverExecutor.executeSaver(parsedResult, codeGenType, appId);
            log.info("文本类代码保存成功，appId={}, codeGenType={}, saveDir={}",
                    appId, codeGenType.getValue(), saveDir.getAbsolutePath());
        } catch (Exception e) {
            log.error("文本类代码保存失败，appId={}, codeGenType={}, error={}",
                    appId, codeGenType.getValue(), e.getMessage(), e);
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
