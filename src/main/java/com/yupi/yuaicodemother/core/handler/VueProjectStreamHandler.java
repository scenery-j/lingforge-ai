package com.yupi.yuaicodemother.core.handler;

import com.yupi.yuaicodemother.model.entity.User;
import com.yupi.yuaicodemother.service.ChatHistoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * Vue 工程流处理器。
 * ReactAgent 的工具消息已在 Facade 中转成前端可读文本，这里只负责收集历史并触发构建。
 */
@Slf4j
@Component
public class VueProjectStreamHandler {

    private final ChatStreamRecorder chatStreamRecorder;

    public VueProjectStreamHandler(ChatStreamRecorder chatStreamRecorder) {
        this.chatStreamRecorder = chatStreamRecorder;
    }

    public Flux<String> handle(Flux<String> originFlux,
                               ChatHistoryService chatHistoryService,
                               long appId, User loginUser) {
        log.info("开始处理 Vue 工程流，appId={}, userId={}", appId, loginUser.getId());
        return chatStreamRecorder.record(originFlux, chatHistoryService, appId, loginUser);
    }
}
