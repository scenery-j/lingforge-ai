package com.yupi.yuaicodemother.core.handler;

import com.yupi.yuaicodemother.model.entity.User;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import com.yupi.yuaicodemother.service.ChatHistoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * 流处理器执行器
 * 根据代码生成类型创建合适的流处理器：
 * 1. 传统的 Flux<String> 流（HTML、MULTI_FILE） -> ChatStreamRecorder
 * 2. ReactAgent 工具消息流（VUE_PROJECT） -> VueProjectStreamHandler
 */
@Slf4j
@Component
public class StreamHandlerExecutor {

    private final VueProjectStreamHandler vueProjectStreamHandler;
    private final ChatStreamRecorder chatStreamRecorder;

    public StreamHandlerExecutor(VueProjectStreamHandler vueProjectStreamHandler,
                                 ChatStreamRecorder chatStreamRecorder) {
        this.vueProjectStreamHandler = vueProjectStreamHandler;
        this.chatStreamRecorder = chatStreamRecorder;
    }

    /**
     * 创建流处理器并处理聊天历史记录
     *
     * @param originFlux         原始流
     * @param chatHistoryService 聊天历史服务
     * @param appId              应用ID
     * @param loginUser          登录用户
     * @param codeGenType        代码生成类型
     * @return 处理后的流
     */
    public Flux<String> doExecute(Flux<String> originFlux,
                                  ChatHistoryService chatHistoryService,
                                  long appId, User loginUser, CodeGenTypeEnum codeGenType) {
        log.info("选择 AI 流处理器，appId={}, userId={}, codeGenType={}",
                appId, loginUser.getId(), codeGenType.getValue());
        return switch (codeGenType) {
            case VUE_PROJECT ->
                    vueProjectStreamHandler.handle(originFlux, chatHistoryService, appId, loginUser);
            case HTML, MULTI_FILE ->
                    chatStreamRecorder.record(originFlux, chatHistoryService, appId, loginUser);
        };
    }
}
