package com.yupi.yuaicodemother.core.handler;

import cn.hutool.core.util.StrUtil;
import com.yupi.yuaicodemother.constant.AppConstant;
import com.yupi.yuaicodemother.core.builder.VueProjectBuilder;
import com.yupi.yuaicodemother.model.entity.User;
import com.yupi.yuaicodemother.model.enums.ChatHistoryMessageTypeEnum;
import com.yupi.yuaicodemother.service.ChatHistoryService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Vue 工程流处理器。
 * ReactAgent 的工具消息已在 Facade 中转成前端可读文本，这里只负责收集历史并触发构建。
 */
@Slf4j
@Component
public class VueProjectStreamHandler {

    @Resource
    private VueProjectBuilder vueProjectBuilder;

    public Flux<String> handle(Flux<String> originFlux,
                               ChatHistoryService chatHistoryService,
                               long appId, User loginUser) {
        StringBuilder chatHistoryStringBuilder = new StringBuilder();
        return originFlux
                .doOnNext(chatHistoryStringBuilder::append)
                .filter(StrUtil::isNotBlank)
                .concatWith(buildProjectStream(appId, chatHistoryStringBuilder))
                .doOnComplete(() -> {
                    String aiResponse = chatHistoryStringBuilder.toString();
                    chatHistoryService.addChatMessage(appId, aiResponse, ChatHistoryMessageTypeEnum.AI.getValue(), loginUser.getId());
                })
                .doOnError(error -> {
                    String errorMessage = "AI回复失败: " + error.getMessage();
                    chatHistoryService.addChatMessage(appId, errorMessage, ChatHistoryMessageTypeEnum.AI.getValue(), loginUser.getId());
                });
    }

    private Flux<String> buildProjectStream(long appId, StringBuilder chatHistoryStringBuilder) {
        return Flux.concat(
                Mono.fromSupplier(() -> appendAndReturn(chatHistoryStringBuilder, "\n\n[构建项目] 正在安装依赖并生成预览...\n\n")),
                Mono.fromCallable(() -> {
                    String projectPath = AppConstant.CODE_OUTPUT_ROOT_DIR + "/vue_project_" + appId;
                    VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectWithResult(projectPath);
                    String output = buildResult.success()
                            ? "\n\n[构建项目] 预览已准备就绪\n\n"
                            : "\n\n[构建项目] 构建失败：" + buildResult.message() + "\n\n";
                    return appendAndReturn(chatHistoryStringBuilder, output);
                })
        );
    }

    private String appendAndReturn(StringBuilder builder, String content) {
        builder.append(content);
        return content;
    }
}
