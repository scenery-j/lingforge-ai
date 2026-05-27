package io.github.sceneryj.lingforgeai.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowState;
import io.github.sceneryj.lingforgeai.workflow.model.QualityResult;
import io.github.sceneryj.lingforgeai.workflow.service.CodeQualityService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CodeQualityCheckNodeTest {

    @Test
    void shouldNotClearPreviousBuildFailureFingerprintWhenQualityPasses() {
        CodeQualityService codeQualityService = mock(CodeQualityService.class);
        when(codeQualityService.check(anyString(), anyString())).thenReturn(QualityResult.pass());
        CodeQualityCheckNode node = new CodeQualityCheckNode(codeQualityService);
        Map<String, Object> data = baseState();
        data.put(CodeGenWorkflowState.LAST_FAILURE_STAGE, "build");
        data.put(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT, "build:error");
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 1);

        Map<String, Object> result = node.apply(new OverAllState(data));

        Assertions.assertEquals(QualityResult.pass(), result.get(CodeGenWorkflowState.QUALITY_RESULT));
        Assertions.assertEquals(0, result.get(CodeGenWorkflowState.RETRY_COUNT));
        Assertions.assertFalse(result.containsKey(CodeGenWorkflowState.LAST_FAILURE_STAGE));
        Assertions.assertFalse(result.containsKey(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT));
        Assertions.assertFalse(result.containsKey(CodeGenWorkflowState.SAME_FAILURE_COUNT));
    }

    private Map<String, Object> baseState() {
        Map<String, Object> data = new HashMap<>();
        data.put(CodeGenWorkflowState.RUN_ID, "run-test");
        data.put(CodeGenWorkflowState.APP_ID, 1L);
        data.put(CodeGenWorkflowState.CODE_GEN_TYPE, "vue_project");
        data.put(CodeGenWorkflowState.GENERATED_CODE_DIR, "/tmp/project");
        data.put(CodeGenWorkflowState.CURRENT_STEP_NO, 5);
        data.put(CodeGenWorkflowState.RETRY_COUNT, 0);
        data.put(CodeGenWorkflowState.LAST_FAILURE_STAGE, "");
        data.put(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT, "");
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 0);
        return data;
    }
}
