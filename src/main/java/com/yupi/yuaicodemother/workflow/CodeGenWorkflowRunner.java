package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Schedulers;

import java.util.UUID;

/**
 * 代码生成 Graph 工作流执行入口。
 */
@Slf4j
@Service
public class CodeGenWorkflowRunner {

    private final CodeGenWorkflowFactory workflowFactory;
    private final CodeGenWorkflowEventPublisher eventPublisher;

    public CodeGenWorkflowRunner(CodeGenWorkflowFactory workflowFactory,
                                 CodeGenWorkflowEventPublisher eventPublisher) {
        this.workflowFactory = workflowFactory;
        this.eventPublisher = eventPublisher;
    }

    public Flux<String> run(Long appId, String message, CodeGenTypeEnum codeGenType) {
        String runId = UUID.randomUUID().toString();
        Sinks.Many<String> sink = Sinks.many().unicast().onBackpressureBuffer();
        eventPublisher.register(runId, sink);
        Mono<Void> graphExecution = Mono.fromRunnable(() -> executeGraph(runId, appId, message, codeGenType))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(error -> {
                    log.warn("Graph 工作流执行失败，runId={}, appId={}, error={}", runId, appId, error.getMessage(), error);
                    eventPublisher.emit(runId, "\n\n[生成失败] " + error.getMessage() + "\n\n");
                })
                .onErrorResume(error -> Mono.empty())
                .doFinally(signal -> {
                    eventPublisher.unregister(runId);
                    sink.tryEmitComplete();
                })
                .then();
        return sink.asFlux()
                .mergeWith(graphExecution.thenMany(Flux.empty()));
    }

    private void executeGraph(String runId, Long appId, String message, CodeGenTypeEnum codeGenType) {
        log.info("启动 Graph 代码生成工作流，runId={}, appId={}, codeGenType={}", runId, appId, codeGenType.getValue());
        RunnableConfig config = RunnableConfig.builder()
                .threadId("workflow:codegen:" + appId + ":" + runId)
                .build();
        workflowFactory.compiledGraph()
                .stream(CodeGenWorkflowState.initialState(runId, appId, message, codeGenType), config)
                .doOnNext(this::logNodeOutput)
                .blockLast();
        log.info("Graph 代码生成工作流完成，runId={}, appId={}", runId, appId);
    }

    private void logNodeOutput(NodeOutput output) {
        if (output == null || output.isSTART() || output.isEND() || output.state() == null) {
            return;
        }
        String currentStep = output.state().value(CodeGenWorkflowState.CURRENT_STEP, "");
        log.info("Graph 节点完成，node={}, step={}", output.node(), currentStep);
    }
}
