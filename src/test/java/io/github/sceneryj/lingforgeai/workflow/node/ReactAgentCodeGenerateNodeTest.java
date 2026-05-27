package io.github.sceneryj.lingforgeai.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import io.github.sceneryj.lingforgeai.core.AiCodeGeneratorFacade;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowState;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReactAgentCodeGenerateNodeTest {

    @Test
    void shouldClearPreviousBuildFailureBeforeRepairGeneration() {
        AiCodeGeneratorFacade facade = mock(AiCodeGeneratorFacade.class);
        when(facade.generateAndSaveCodeEventStream(any(), any(), anyLong(), anyBoolean()))
                .thenReturn(Flux.empty());
        ReactAgentCodeGenerateNode node = new ReactAgentCodeGenerateNode(facade);
        Map<String, Object> data = baseState();
        data.put(CodeGenWorkflowState.BUILD_SUCCESS, false);
        data.put(CodeGenWorkflowState.BUILD_ERROR_MESSAGE, "npm run build 执行失败");
        data.put(CodeGenWorkflowState.LAST_FAILURE_STAGE, "build");
        data.put(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT, "build:error");
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 1);

        Map<String, Object> result = node.apply(new OverAllState(data));

        Assertions.assertEquals(true, result.get(CodeGenWorkflowState.BUILD_SUCCESS));
        Assertions.assertEquals("", result.get(CodeGenWorkflowState.BUILD_ERROR_MESSAGE));
        Assertions.assertFalse(result.containsKey(CodeGenWorkflowState.LAST_FAILURE_STAGE));
        Assertions.assertFalse(result.containsKey(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT));
        Assertions.assertFalse(result.containsKey(CodeGenWorkflowState.SAME_FAILURE_COUNT));
    }

    @Test
    void shouldContinueWorkflowWhenGenerationStreamFailsAfterPartialFilesWritten() {
        AiCodeGeneratorFacade facade = mock(AiCodeGeneratorFacade.class);
        when(facade.generateAndSaveCodeEventStream(any(), any(), anyLong(), anyBoolean()))
                .thenReturn(Flux.concat(
                        Flux.just(WorkflowStreamEvent.fileOperation(
                                1L,
                                CodeGenTypeEnum.VUE_PROJECT.getValue(),
                                "write_file",
                                "已写入 src/main.js",
                                Map.of("filePath", "src/main.js")
                        )),
                        Flux.error(new RuntimeException("Connection prematurely closed BEFORE response"))
                ));
        ReactAgentCodeGenerateNode node = new ReactAgentCodeGenerateNode(facade);

        Map<String, Object> result = node.apply(new OverAllState(baseState()));
        @SuppressWarnings("unchecked")
        Flux<Object> generationStream = (Flux<Object>) result.get(CodeGenWorkflowState.GENERATION_STREAM);
        List<Object> events = generationStream.collectList().block();

        Assertions.assertNotNull(events);
        Assertions.assertFalse(events.isEmpty());
        Assertions.assertTrue(events.stream()
                .filter(WorkflowStreamEvent.class::isInstance)
                .map(WorkflowStreamEvent.class::cast)
                .anyMatch(event -> "generation_warning".equals(event.eventType())));
    }

    private Map<String, Object> baseState() {
        Map<String, Object> data = new HashMap<>();
        data.put(CodeGenWorkflowState.RUN_ID, "run-test");
        data.put(CodeGenWorkflowState.APP_ID, 1L);
        data.put(CodeGenWorkflowState.CODE_GEN_TYPE, CodeGenTypeEnum.VUE_PROJECT.getValue());
        data.put(CodeGenWorkflowState.ORIGINAL_PROMPT, "修复构建错误");
        data.put(CodeGenWorkflowState.REQUIREMENTS, "");
        data.put(CodeGenWorkflowState.PLAN, "");
        data.put(CodeGenWorkflowState.PROJECT_SUMMARY, "");
        data.put(CodeGenWorkflowState.DESIGN_DECISIONS, "");
        data.put(CodeGenWorkflowState.BUSINESS_CONTEXT, "");
        data.put(CodeGenWorkflowState.MESSAGES, List.of());
        data.put(CodeGenWorkflowState.CURRENT_STEP_NO, 5);
        data.put(CodeGenWorkflowState.QUALITY_RESULT, io.github.sceneryj.lingforgeai.workflow.model.QualityResult.pass());
        return data;
    }
}
