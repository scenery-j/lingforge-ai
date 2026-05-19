package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import cn.hutool.core.util.StrUtil;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 代码生成 Graph 工作流执行入口。
 */
@Slf4j
@Service
public class CodeGenWorkflowRunner {

    private final CodeGenWorkflowFactory workflowFactory;

    public CodeGenWorkflowRunner(CodeGenWorkflowFactory workflowFactory) {
        this.workflowFactory = workflowFactory;
    }

    public Flux<String> run(Long appId, String message, CodeGenTypeEnum codeGenType) {
        String runId = UUID.randomUUID().toString();
        log.info("启动 Graph 代码生成工作流，runId={}, appId={}, codeGenType={}", runId, appId, codeGenType.getValue());
        RunnableConfig config = RunnableConfig.builder()
                .threadId("workflow:codegen:" + appId + ":" + runId)
                .build();
        WorkflowOutputState outputState = new WorkflowOutputState();
        return workflowFactory.compiledGraph()
                .stream(CodeGenWorkflowState.initialState(runId, appId, message, codeGenType), config)
                .concatMap(output -> toOutputChunks(output, outputState))
                .doOnComplete(() -> log.info("Graph 代码生成工作流完成，runId={}, appId={}", runId, appId))
                .doOnError(error -> log.warn("Graph 工作流执行失败，runId={}, appId={}, error={}", runId, appId, error.getMessage(), error))
                .onErrorResume(error -> Flux.just(WorkflowStreamEvent.error(appId, codeGenType.getValue(), error.getMessage()).displayText()))
                .filter(StrUtil::isNotBlank);
    }

    private Flux<String> toOutputChunks(NodeOutput output, WorkflowOutputState outputState) {
        if (output == null || output.isSTART() || output.isEND() || output.state() == null) {
            return Flux.empty();
        }
        String currentStep = output.state().value(CodeGenWorkflowState.CURRENT_STEP, "");
        log.info("Graph 节点完成，node={}, step={}", output.node(), currentStep);
        return Flux.concat(
                toStreamingChunk(output),
                toStateEventChunks(output, outputState)
        );
    }

    private Flux<String> toStreamingChunk(NodeOutput output) {
        if (output instanceof StreamingOutput<?> streamingOutput) {
            Object originData = streamingOutput.getOriginData();
            if (originData instanceof WorkflowStreamEvent event) {
                return Flux.just(event.displayText());
            }
            if (originData instanceof String text) {
                return Flux.just(text);
            }
            String chunk = streamingOutput.chunk();
            if (StrUtil.isNotBlank(chunk)) {
                return Flux.just(chunk);
            }
        }
        return Flux.empty();
    }

    private Flux<String> toStateEventChunks(NodeOutput output, WorkflowOutputState outputState) {
        Object eventsValue = output.state().data().get(CodeGenWorkflowState.WORKFLOW_EVENTS);
        if (eventsValue instanceof WorkflowStreamEvent event) {
            return toEventChunk(output, event, outputState);
        }
        if (eventsValue instanceof Collection<?> events) {
            return Flux.fromIterable(events)
                    .filter(WorkflowStreamEvent.class::isInstance)
                    .map(WorkflowStreamEvent.class::cast)
                    .concatMap(event -> toEventChunk(output, event, outputState));
        }
        return Flux.empty();
    }

    private Flux<String> toEventChunk(NodeOutput output,
                                      WorkflowStreamEvent event,
                                      WorkflowOutputState outputState) {
        String eventKey = output.node() + ":" + event.eventType() + ":" + event.stepNo() + ":" + event.displayText();
        if (!outputState.seenEvents.add(eventKey)) {
            return Flux.empty();
        }
        return Flux.just(event.displayText());
    }

    private static class WorkflowOutputState {
        private final Set<String> seenEvents = new HashSet<>();
    }
}
