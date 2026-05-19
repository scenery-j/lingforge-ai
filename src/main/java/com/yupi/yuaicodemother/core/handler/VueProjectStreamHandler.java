package com.yupi.yuaicodemother.core.handler;

import cn.hutool.core.util.StrUtil;
import com.yupi.yuaicodemother.constant.AppConstant;
import com.yupi.yuaicodemother.core.builder.VueProjectBuilder;
import com.yupi.yuaicodemother.model.entity.User;
import com.yupi.yuaicodemother.service.ChatHistoryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Vue 工程流处理器。
 * ReactAgent 的工具消息已在 Facade 中转成前端可读文本，这里只负责收集历史并触发构建。
 */
@Slf4j
@Component
public class VueProjectStreamHandler {

    private final VueProjectBuilder vueProjectBuilder;
    private final ChatStreamRecorder chatStreamRecorder;

    public VueProjectStreamHandler(VueProjectBuilder vueProjectBuilder,
                                   ChatStreamRecorder chatStreamRecorder) {
        this.vueProjectBuilder = vueProjectBuilder;
        this.chatStreamRecorder = chatStreamRecorder;
    }

    public Flux<String> handle(Flux<String> originFlux,
                               ChatHistoryService chatHistoryService,
                               long appId, User loginUser) {
        log.info("开始处理 Vue 工程流，appId={}, userId={}", appId, loginUser.getId());
        Flux<String> streamWithBuild = originFlux
                .filter(StrUtil::isNotBlank)
                .concatWith(buildProjectStream(appId));
        return chatStreamRecorder.record(streamWithBuild, chatHistoryService, appId, loginUser);
    }

    private Flux<String> buildProjectStream(long appId) {
        return Flux.concat(
                Mono.just("\n\n[构建项目] 正在安装依赖并生成预览...\n\n"),
                Mono.fromCallable(() -> {
                    String projectPath = AppConstant.CODE_OUTPUT_ROOT_DIR + "/vue_project_" + appId;
                    log.info("开始构建 Vue 工程，appId={}, projectPath={}", appId, projectPath);
                    VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectWithResult(projectPath, false);
                    if (buildResult.success()) {
                        log.info("Vue 工程构建完成，appId={}", appId);
                    } else {
                        log.warn("Vue 工程构建失败，appId={}, message={}", appId, buildResult.message());
                    }
                    return buildResult.success()
                            ? "\n\n[构建项目] 预览已准备就绪\n\n"
                            : "\n\n[构建项目] 构建失败：" + buildResult.message() + "\n\n";
                }).subscribeOn(Schedulers.boundedElastic())
        );
    }
}
