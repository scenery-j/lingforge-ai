package io.github.sceneryj.lingforgeai.workflow;

import com.alibaba.cloud.ai.graph.OverAllState;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.model.QualityResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

class QualityRouteTest {

    private final QualityRoute route = new QualityRoute();

    @Test
    void routeToBuildWhenVueProjectPassed() {
        OverAllState state = state(CodeGenTypeEnum.VUE_PROJECT, QualityResult.pass(), 0);
        Assertions.assertEquals("build", route.apply(state));
    }

    @Test
    void routeToSkipBuildWhenHtmlPassed() {
        OverAllState state = state(CodeGenTypeEnum.HTML, QualityResult.pass(), 0);
        Assertions.assertEquals("skip_build", route.apply(state));
    }

    @Test
    void routeToRetryWhenQualityFailedWithinLimit() {
        OverAllState state = state(CodeGenTypeEnum.VUE_PROJECT, QualityResult.fail("error", "fix"), 1);
        Assertions.assertEquals("retry", route.apply(state));
    }

    @Test
    void routeToFinishWhenQualityFailedOverLimit() {
        OverAllState state = state(CodeGenTypeEnum.VUE_PROJECT, QualityResult.fail("error", "fix"), 2);
        Assertions.assertEquals("finish", route.apply(state));
    }

    @Test
    void routeToRetryWhenBuildFailedFirstTime() {
        Map<String, Object> data = stateData(CodeGenTypeEnum.VUE_PROJECT, QualityResult.pass(), 0);
        data.put(CodeGenWorkflowState.BUILD_SUCCESS, false);
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 1);
        OverAllState state = new OverAllState(data);
        Assertions.assertEquals("retry", route.apply(state));
    }

    @Test
    void routeToFinishWhenSameBuildFailureRepeats() {
        Map<String, Object> data = stateData(CodeGenTypeEnum.VUE_PROJECT, QualityResult.pass(), 0);
        data.put(CodeGenWorkflowState.BUILD_SUCCESS, false);
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 2);
        OverAllState state = new OverAllState(data);
        Assertions.assertEquals("finish", route.apply(state));
    }

    private OverAllState state(CodeGenTypeEnum codeGenType, QualityResult qualityResult, int retryCount) {
        return new OverAllState(stateData(codeGenType, qualityResult, retryCount));
    }

    private Map<String, Object> stateData(CodeGenTypeEnum codeGenType, QualityResult qualityResult, int retryCount) {
        Map<String, Object> data = new HashMap<>();
        data.put(CodeGenWorkflowState.RUN_ID, "test-run");
        data.put(CodeGenWorkflowState.CODE_GEN_TYPE, codeGenType.getValue());
        data.put(CodeGenWorkflowState.QUALITY_RESULT, qualityResult);
        data.put(CodeGenWorkflowState.RETRY_COUNT, retryCount);
        data.put(CodeGenWorkflowState.BUILD_SUCCESS, true);
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 0);
        return data;
    }
}
