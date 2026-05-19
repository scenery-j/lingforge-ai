package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CodeGenWorkflowRunnerTest {

    @Test
    void runShouldEmitStateEventsAndEmbeddedStreamEvents() throws Exception {
        CompiledGraph graph = new StateGraph("runner_event_test", CodeGenWorkflowState.keyStrategyFactory())
                .addNode("prepare", node_async(state -> CodeGenWorkflowState.stepEvent(state, "prepare", "准备生成")))
                .addNode("stream", node_async(state -> {
                    Map<String, Object> result = new HashMap<>();
                    result.put(CodeGenWorkflowState.CURRENT_STEP, "流式生成");
                    result.put(CodeGenWorkflowState.GENERATION_STREAM, Flux.just(
                            WorkflowStreamEvent.text("stream", "\n\n[流事件] 开始\n\n"),
                            "chunk"
                    ));
                    return result;
                }))
                .addEdge(START, "prepare")
                .addEdge("prepare", "stream")
                .addEdge("stream", END)
                .compile();

        CodeGenWorkflowFactory workflowFactory = mock(CodeGenWorkflowFactory.class);
        when(workflowFactory.compiledGraph()).thenReturn(graph);
        CodeGenWorkflowRunner runner = new CodeGenWorkflowRunner(workflowFactory);

        List<String> chunks = runner.run(1L, "生成博客", CodeGenTypeEnum.VUE_PROJECT)
                .collectList()
                .block();

        Assertions.assertNotNull(chunks);
        Assertions.assertTrue(chunks.stream().anyMatch(chunk -> chunk.contains("STEP 1：准备生成")));
        Assertions.assertTrue(chunks.stream().anyMatch(chunk -> chunk.contains("[流事件] 开始")));
        Assertions.assertTrue(chunks.stream().anyMatch("chunk"::equals));
    }

}
