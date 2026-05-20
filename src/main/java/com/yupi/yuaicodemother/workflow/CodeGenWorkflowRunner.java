package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.store.Store;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.*;

/**
 * 统一 Graph 工作流执行入口。
 *
 * <p>threadId = "app:chat:{appId}"，同一应用的所有对话共享状态。
 * Store 通过 RunnableConfig 传入，NodeActionWithConfig 节点内访问。
 */
@Slf4j
@Service
public class CodeGenWorkflowRunner {

    private final CodeGenWorkflowFactory workflowFactory;

    public CodeGenWorkflowRunner(CodeGenWorkflowFactory workflowFactory) {
        this.workflowFactory = workflowFactory;
    }

    public Flux<WorkflowStreamEvent> run(Long appId,
                                         String message,
                                         CodeGenTypeEnum codeGenType,
                                         Store store) {
        String runId = UUID.randomUUID().toString();
        log.info("启动统一聊天 Graph 工作流，runId={}, appId={}", runId, appId);

        RunnableConfig.Builder configBuilder = RunnableConfig.builder()
                .threadId("app:chat:" + appId);
        if (store != null) {
            configBuilder.store(store);
        }
        RunnableConfig config = configBuilder.build();

        WorkflowOutputState outputState = new WorkflowOutputState();
        return workflowFactory.compiledGraph()
                .stream(CodeGenWorkflowState.initialState(runId, appId, message, codeGenType), config)
                .concatMap(output -> toOutputEvents(output, outputState, appId, codeGenType))
                .doOnComplete(() -> log.info("Graph 工作流完成，runId={}, appId={}", runId, appId))
                .doOnError(error -> log.warn("Graph 工作流执行失败，runId={}, appId={}, error={}",
                        runId, appId, error.getMessage(), error))
                .onErrorResume(error -> Flux.just(
                        WorkflowStreamEvent.error(appId, codeGenType.getValue(), error.getMessage())))
                .filter(event -> event != null
                        && (StrUtil.isNotBlank(event.displayText()) || event.payload() != null));
    }

    private Flux<WorkflowStreamEvent> toOutputEvents(NodeOutput output,
                                                     WorkflowOutputState outputState,
                                                     Long appId,
                                                     CodeGenTypeEnum codeGenType) {
        if (output == null || output.isSTART() || output.isEND() || output.state() == null) {
            return Flux.empty();
        }
        String currentStep = output.state().value(CodeGenWorkflowState.CURRENT_STEP, "");
        log.info("Graph 节点完成，node={}, step={}", output.node(), currentStep);
        return Flux.concat(
                toStreamingEvent(output, appId, codeGenType),
                toStateEvents(output, outputState, appId, codeGenType)
        );
    }

    private Flux<WorkflowStreamEvent> toStreamingEvent(NodeOutput output,
                                                       Long appId,
                                                       CodeGenTypeEnum codeGenType) {
        if (output instanceof StreamingOutput<?> streamingOutput) {
            Object originData = streamingOutput.getOriginData();
            if (originData instanceof WorkflowStreamEvent event) {
                return Flux.just(event.withRuntimeDefaults(appId, codeGenType.getValue(), output.node()));
            }
            if (originData instanceof String text) {
                return Flux.just(WorkflowStreamEvent.text(output.node(), text)
                        .withRuntimeDefaults(appId, codeGenType.getValue(), output.node()));
            }
            String chunk = streamingOutput.chunk();
            if (StrUtil.isNotBlank(chunk)) {
                return Flux.just(WorkflowStreamEvent.text(output.node(), chunk)
                        .withRuntimeDefaults(appId, codeGenType.getValue(), output.node()));
            }
        }
        return Flux.empty();
    }

    private Flux<WorkflowStreamEvent> toStateEvents(NodeOutput output,
                                                    WorkflowOutputState outputState,
                                                    Long appId,
                                                    CodeGenTypeEnum codeGenType) {
        Object eventsValue = output.state().data().get(CodeGenWorkflowState.WORKFLOW_EVENTS);
        if (eventsValue instanceof WorkflowStreamEvent event) {
            return toEvent(output, event, outputState, appId, codeGenType);
        }
        if (eventsValue instanceof Collection<?> events) {
            return Flux.fromIterable(events)
                    .filter(WorkflowStreamEvent.class::isInstance)
                    .map(WorkflowStreamEvent.class::cast)
                    .concatMap(event -> toEvent(output, event, outputState, appId, codeGenType));
        }
        return Flux.empty();
    }

    private Flux<WorkflowStreamEvent> toEvent(NodeOutput output,
                                              WorkflowStreamEvent event,
                                              WorkflowOutputState outputState,
                                              Long appId,
                                              CodeGenTypeEnum codeGenType) {
        String eventKey = StrUtil.isNotBlank(event.eventId())
                ? event.eventId()
                : event.eventType() + ":" + event.stepNo() + ":" + event.displayText();
        if (!outputState.seenEvents.add(eventKey)) {
            return Flux.empty();
        }
        return Flux.just(event.withRuntimeDefaults(appId, codeGenType.getValue(), output.node()));
    }

    private static class WorkflowOutputState {
        private final Set<String> seenEvents = new HashSet<>();
    }
}
