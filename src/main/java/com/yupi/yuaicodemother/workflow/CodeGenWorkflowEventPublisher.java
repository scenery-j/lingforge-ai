package com.yupi.yuaicodemother.workflow;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Sinks;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工作流节点向外部 SSE 流发布文本 chunk 的轻量通道。
 */
@Slf4j
@Component
public class CodeGenWorkflowEventPublisher {

    private final Map<String, Sinks.Many<String>> sinks = new ConcurrentHashMap<>();

    public void register(String runId, Sinks.Many<String> sink) {
        sinks.put(runId, sink);
    }

    public void unregister(String runId) {
        sinks.remove(runId);
    }

    public void emit(String runId, String chunk) {
        Sinks.Many<String> sink = sinks.get(runId);
        if (sink == null || chunk == null || chunk.isBlank()) {
            return;
        }
        Sinks.EmitResult result = sink.tryEmitNext(chunk);
        if (result.isFailure()) {
            log.debug("工作流 SSE chunk 发布失败，runId={}, result={}", runId, result);
        }
    }
}
