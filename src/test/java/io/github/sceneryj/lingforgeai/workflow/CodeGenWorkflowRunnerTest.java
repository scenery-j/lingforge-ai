package io.github.sceneryj.lingforgeai.workflow;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.StateGraph;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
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

        List<WorkflowStreamEvent> chunks = runner.run(1L, "生成博客", CodeGenTypeEnum.VUE_PROJECT, null
                )
                .collectList()
                .block();

        Assertions.assertNotNull(chunks);
        Assertions.assertTrue(chunks.stream().anyMatch(event -> "chunk".equals(event.displayText())));
    }

    @Test
    void runShouldPreserveGeneralChatMarkdownStructuralChunks() throws Exception {
        CompiledGraph graph = new StateGraph("runner_general_chat_markdown_test", CodeGenWorkflowState.keyStrategyFactory())
                .addNode("general_chat", node_async(state -> Map.of(
                        CodeGenWorkflowState.CURRENT_STEP, "普通对话",
                        CodeGenWorkflowState.GENERATION_STREAM, Flux.just(
                                "## 标题",
                                "\n",
                                "|",
                                "---"
                        )
                )))
                .addEdge(START, "general_chat")
                .addEdge("general_chat", END)
                .compile();

        CodeGenWorkflowFactory workflowFactory = mock(CodeGenWorkflowFactory.class);
        when(workflowFactory.compiledGraph()).thenReturn(graph);
        CodeGenWorkflowRunner runner = new CodeGenWorkflowRunner(workflowFactory);

        List<String> chunks = runner.run(1L, "解释 Vue API", CodeGenTypeEnum.VUE_PROJECT, null)
                .map(WorkflowStreamEvent::displayText)
                .collectList()
                .block();

        Assertions.assertNotNull(chunks);
        Assertions.assertEquals(List.of("## 标题", "\n", "|", "---"), chunks);
    }

}
