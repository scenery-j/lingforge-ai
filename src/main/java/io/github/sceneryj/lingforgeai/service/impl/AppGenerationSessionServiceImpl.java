package io.github.sceneryj.lingforgeai.service.impl;

import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.service.AppGenerationSessionService;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 内存级应用生成会话注册表。
 *
 * <p>开发/单机运行时用于保证刷新页面不会重复启动生成流程。这里解决的是源头机制问题：
 * 同一个 appId 只能拥有一个运行中的真实 source，浏览器连接只是订阅者。</p>
 *
 * <p>生命周期由三个部分组成：</p>
 * <ul>
 *     <li>{@link ConcurrentHashMap} 保存 appId 到运行中会话的映射，用于互斥启动。</li>
 *     <li>replay sink 缓存本轮会话已发生事件，刷新或重连后的新订阅者先回放，再接实时事件。</li>
 *     <li>source complete/error 后标记 terminal 并移除会话，后续进入页面应改走历史和代码树。</li>
 * </ul>
 */
@Service
@Slf4j
public class AppGenerationSessionServiceImpl implements AppGenerationSessionService {

    private final Map<Long, GenerationSession> sessions = new ConcurrentHashMap<>();

    @Override
    public Flux<WorkflowStreamEvent> subscribeOrStart(Long appId,
                                                      String message,
                                                      CodeGenTypeEnum codeGenType,
                                                      Flux<WorkflowStreamEvent> source) {
        AtomicBoolean shouldStart = new AtomicBoolean(false);
        // compute 只负责注册或复用会话，不在 map 更新过程中订阅 source。
        // 这样可以避免 source 同步完成时递归修改 sessions，也让真实生成流程脱离浏览器连接生命周期。
        GenerationSession session = sessions.compute(appId, (key, existing) -> {
            if (existing != null && !existing.terminal.get()) {
                log.info("复用运行中的应用生成会话，appId={}, codeGenType={}", appId, existing.codeGenType);
                return existing;
            }
            shouldStart.set(true);
            return new GenerationSession(codeGenType.getValue());
        });
        if (shouldStart.get()) {
            log.info("创建应用生成会话，appId={}, codeGenType={}, messageLength={}",
                    appId, codeGenType.getValue(), message == null ? 0 : message.length());
            startSource(appId, source, session);
        }
        return session.sink.asFlux();
    }

    @Override
    public boolean isRunning(Long appId) {
        GenerationSession session = sessions.get(appId);
        return session != null && !session.terminal.get();
    }

    private void startSource(Long appId, Flux<WorkflowStreamEvent> source, GenerationSession session) {
        // source 在后端独立启动：SSE 客户端刷新或断开只会取消自己的订阅，
        // 不会取消这里的真实生成流程。所有事件写入 replay sink，供当前和后续订阅者消费。
        source.doOnNext(event -> session.sink.emitNext(event, Sinks.EmitFailureHandler.FAIL_FAST))
                .doOnError(error -> {
                    session.terminal.set(true);
                    session.sink.emitError(error, Sinks.EmitFailureHandler.FAIL_FAST);
                    sessions.remove(appId, session);
                    log.warn("应用生成会话异常结束，appId={}, message={}", appId, error.getMessage());
                })
                .doOnComplete(() -> {
                    session.terminal.set(true);
                    session.sink.emitComplete(Sinks.EmitFailureHandler.FAIL_FAST);
                    sessions.remove(appId, session);
                    log.info("应用生成会话完成，appId={}", appId);
                })
                .subscribe();
    }

    private static final class GenerationSession {
        private final String codeGenType;
        private final Sinks.Many<WorkflowStreamEvent> sink = Sinks.many().replay().all();
        private final AtomicBoolean terminal = new AtomicBoolean(false);

        private GenerationSession(String codeGenType) {
            this.codeGenType = codeGenType;
        }
    }
}
