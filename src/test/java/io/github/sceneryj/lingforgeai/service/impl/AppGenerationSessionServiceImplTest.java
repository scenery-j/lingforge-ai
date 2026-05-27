package io.github.sceneryj.lingforgeai.service.impl;

import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

class AppGenerationSessionServiceImplTest {

    @Test
    void shouldReuseRunningSessionAndReplayEventsWithoutRestartingSource() {
        AppGenerationSessionServiceImpl service = new AppGenerationSessionServiceImpl();
        AtomicInteger subscribeCount = new AtomicInteger();
        Flux<WorkflowStreamEvent> source = Flux.defer(() -> {
            subscribeCount.incrementAndGet();
            return Flux.just(
                    WorkflowStreamEvent.step(1L, "vue_project", "load_memory", 1, "加载项目上下文", null),
                    WorkflowStreamEvent.stepDetail(1L, "vue_project", "load_memory", 1, "已载入项目上下文。")
            ).delayElements(Duration.ofMillis(20));
        });

        Flux<WorkflowStreamEvent> first = service.subscribeOrStart(1L, "生成登录页", CodeGenTypeEnum.VUE_PROJECT, source);
        List<WorkflowStreamEvent> firstEvents = first.take(1).collectList().block(Duration.ofSeconds(2));
        Assertions.assertNotNull(firstEvents);
        Assertions.assertEquals(1, firstEvents.size());
        Assertions.assertEquals("chat_step", firstEvents.get(0).eventType());

        Flux<WorkflowStreamEvent> second = service.subscribeOrStart(
                1L,
                "生成登录页",
                CodeGenTypeEnum.VUE_PROJECT,
                Flux.error(new IllegalStateException("不应该重新启动工作流"))
        );

        List<WorkflowStreamEvent> secondEvents = second.collectList().block(Duration.ofSeconds(2));
        Assertions.assertNotNull(secondEvents);
        Assertions.assertEquals(2, secondEvents.size());
        Assertions.assertEquals("chat_step", secondEvents.get(0).eventType());
        Assertions.assertEquals("step_detail", secondEvents.get(1).eventType());
        Assertions.assertEquals(1, subscribeCount.get());
        Assertions.assertFalse(service.isRunning(1L));
    }

    @Test
    void shouldAllowNewSessionAfterPreviousCompleted() {
        AppGenerationSessionServiceImpl service = new AppGenerationSessionServiceImpl();
        AtomicInteger subscribeCount = new AtomicInteger();

        List<WorkflowStreamEvent> firstEvents = service.subscribeOrStart(1L, "第一次", CodeGenTypeEnum.VUE_PROJECT,
                Flux.defer(() -> {
                    subscribeCount.incrementAndGet();
                    return Flux.just(WorkflowStreamEvent.stepDetail(1L, "vue_project", "node", 1, "first"));
                })).collectList().block(Duration.ofSeconds(2));
        Assertions.assertNotNull(firstEvents);
        Assertions.assertEquals(List.of("first"), firstEvents.stream().map(WorkflowStreamEvent::displayText).toList());

        List<WorkflowStreamEvent> secondEvents = service.subscribeOrStart(1L, "第二次", CodeGenTypeEnum.VUE_PROJECT,
                Flux.defer(() -> {
                    subscribeCount.incrementAndGet();
                    return Flux.just(WorkflowStreamEvent.stepDetail(1L, "vue_project", "node", 1, "second"));
                })).collectList().block(Duration.ofSeconds(2));
        Assertions.assertNotNull(secondEvents);
        Assertions.assertEquals(List.of("second"), secondEvents.stream().map(WorkflowStreamEvent::displayText).toList());

        Assertions.assertEquals(2, subscribeCount.get());
    }
}
