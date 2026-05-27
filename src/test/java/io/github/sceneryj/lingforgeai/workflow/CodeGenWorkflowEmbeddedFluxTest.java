package io.github.sceneryj.lingforgeai.workflow;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

class CodeGenWorkflowEmbeddedFluxTest {

    @Test
    void graphShouldEmitEmbeddedFluxElementsAsNodeOutputs() throws GraphStateException {
        CompiledGraph graph = new StateGraph("embedded_flux_test", CodeGenWorkflowState.keyStrategyFactory())
                .addNode("stream_node", node_async(state -> Map.of(
                        CodeGenWorkflowState.GENERATION_STREAM, Flux.just("chunk-a", "chunk-b"),
                        CodeGenWorkflowState.CURRENT_STEP, "streaming"
                )))
                .addEdge(START, "stream_node")
                .addEdge("stream_node", END)
                .compile();

        List<String> chunks = graph.stream(CodeGenWorkflowState.initialState(
                        "test-run",
                        1L,
                        "hello",
                        io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum.VUE_PROJECT))
                .filter(output -> "stream_node".equals(output.node()))
                .map(output -> {
                    if (output instanceof com.alibaba.cloud.ai.graph.streaming.StreamingOutput<?> streamingOutput) {
                        return String.valueOf(streamingOutput.getOriginData());
                    }
                    return "";
                })
                .filter(text -> !text.isBlank())
                .collectList()
                .block();

        Assertions.assertEquals(List.of("chunk-a", "chunk-b"), chunks);
    }
}
