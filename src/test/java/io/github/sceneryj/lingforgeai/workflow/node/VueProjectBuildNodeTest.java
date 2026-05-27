package io.github.sceneryj.lingforgeai.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import io.github.sceneryj.lingforgeai.core.builder.VueProjectBuilder;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowState;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

class VueProjectBuildNodeTest {

    @Test
    void shouldRecordBuildFailureFingerprintAndRetryCount() {
        VueProjectBuilder builder = new StubVueProjectBuilder(
                new VueProjectBuilder.BuildResult(false,
                        "npm run build 执行失败，退出码: 1\n" +
                                "/Users/scenery/Documents/Java/IdeaWorkSpace/lingforge-ai/tmp/code_output/vue_project_414434338531594240/src/pages/AboutPage.vue:18:19")
        );
        VueProjectBuildNode node = new VueProjectBuildNode(builder);

        OverAllState state = new OverAllState(baseState());
        Map<String, Object> result = node.apply(state);

        Assertions.assertEquals(false, result.get(CodeGenWorkflowState.BUILD_SUCCESS));
        Assertions.assertEquals(1, result.get(CodeGenWorkflowState.RETRY_COUNT));
        Assertions.assertEquals("build", result.get(CodeGenWorkflowState.LAST_FAILURE_STAGE));
        Assertions.assertEquals(1, result.get(CodeGenWorkflowState.SAME_FAILURE_COUNT));
        String fingerprint = (String) result.get(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT);
        Assertions.assertNotNull(fingerprint);
        Assertions.assertTrue(fingerprint.contains("<path>"));
        Assertions.assertFalse(fingerprint.contains("/Users/scenery/Documents/Java/IdeaWorkSpace/lingforge-ai"));
        Assertions.assertFalse(fingerprint.contains("414434338531594240"));
    }

    @Test
    void shouldIncreaseSameFailureCountWhenFingerprintRepeats() {
        VueProjectBuilder builder = new StubVueProjectBuilder(
                new VueProjectBuilder.BuildResult(false,
                        "npm run build 执行失败，退出码: 1\n" +
                                "/Users/scenery/Documents/Java/IdeaWorkSpace/lingforge-ai/tmp/code_output/vue_project_414434338531594240/src/pages/AboutPage.vue:18:19")
        );
        VueProjectBuildNode node = new VueProjectBuildNode(builder);

        Map<String, Object> firstResult = node.apply(new OverAllState(baseState()));
        String fingerprint = (String) firstResult.get(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT);

        Map<String, Object> data = baseState();
        data.put(CodeGenWorkflowState.LAST_FAILURE_STAGE, "build");
        data.put(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT, fingerprint);
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 1);
        OverAllState state = new OverAllState(data);

        Map<String, Object> result = node.apply(state);
        Assertions.assertEquals(2, result.get(CodeGenWorkflowState.SAME_FAILURE_COUNT));
    }

    private Map<String, Object> baseState() {
        Map<String, Object> data = new HashMap<>();
        data.put(CodeGenWorkflowState.RUN_ID, "run-test");
        data.put(CodeGenWorkflowState.APP_ID, 1L);
        data.put(CodeGenWorkflowState.CODE_GEN_TYPE, CodeGenTypeEnum.VUE_PROJECT.getValue());
        data.put(CodeGenWorkflowState.GENERATED_CODE_DIR, "/tmp/project");
        data.put(CodeGenWorkflowState.CURRENT_STEP_NO, 5);
        data.put(CodeGenWorkflowState.RETRY_COUNT, 0);
        data.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, 0);
        data.put(CodeGenWorkflowState.LAST_FAILURE_STAGE, "");
        data.put(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT, "");
        return data;
    }

    private static final class StubVueProjectBuilder extends VueProjectBuilder {

        private final BuildResult buildResult;

        private StubVueProjectBuilder(BuildResult buildResult) {
            this.buildResult = buildResult;
        }

        @Override
        public BuildResult buildProjectWithResult(String projectPath, boolean reuseDist) {
            return buildResult;
        }
    }
}
