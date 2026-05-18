package com.yupi.yuaicodemother.core.handler;

import com.yupi.yuaicodemother.model.entity.User;
import com.yupi.yuaicodemother.model.enums.ChatHistoryMessageTypeEnum;
import com.yupi.yuaicodemother.service.ChatHistoryService;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * AI 流式响应历史记录器。
 */
@Component
public class ChatStreamRecorder {

    public Flux<String> record(Flux<String> originFlux,
                               ChatHistoryService chatHistoryService,
                               long appId,
                               User loginUser) {
        StringBuilder aiResponseBuilder = new StringBuilder();
        return originFlux
                .doOnNext(aiResponseBuilder::append)
                .doOnComplete(() -> chatHistoryService.addChatMessage(
                        appId,
                        aiResponseBuilder.toString(),
                        ChatHistoryMessageTypeEnum.AI.getValue(),
                        loginUser.getId()))
                .doOnError(error -> chatHistoryService.addChatMessage(
                        appId,
                        "AI回复失败: " + error.getMessage(),
                        ChatHistoryMessageTypeEnum.AI.getValue(),
                        loginUser.getId()));
    }
}
