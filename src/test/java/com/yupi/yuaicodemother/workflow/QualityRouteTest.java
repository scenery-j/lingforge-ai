package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import com.yupi.yuaicodemother.workflow.model.QualityResult;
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

    private OverAllState state(CodeGenTypeEnum codeGenType, QualityResult qualityResult, int retryCount) {
        Map<String, Object> data = new HashMap<>();
        data.put(CodeGenWorkflowState.RUN_ID, "test-run");
        data.put(CodeGenWorkflowState.CODE_GEN_TYPE, codeGenType.getValue());
        data.put(CodeGenWorkflowState.QUALITY_RESULT, qualityResult);
        data.put(CodeGenWorkflowState.RETRY_COUNT, retryCount);
        return new OverAllState(data);
    }
}
