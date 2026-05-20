package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.core.builder.VueProjectBuilder;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 构建 Vue 项目。
 */
@Slf4j
public class VueProjectBuildNode implements NodeAction {

    private final VueProjectBuilder vueProjectBuilder;

    public VueProjectBuildNode(VueProjectBuilder vueProjectBuilder) {
        this.vueProjectBuilder = vueProjectBuilder;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String runId = CodeGenWorkflowState.runId(state);
        String generatedCodeDir = state.value(CodeGenWorkflowState.GENERATED_CODE_DIR, "");
        log.info("开始构建项目，runId={}, dir={}", runId, generatedCodeDir);
        long startTime = System.currentTimeMillis();
        VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectWithResult(generatedCodeDir, false);
        String buildResultDir = buildResult.success()
                ? generatedCodeDir + File.separator + "dist"
                : generatedCodeDir;
        log.info("构建完成，runId={}, success={}, elapsed={}ms", runId, buildResult.success(),
                System.currentTimeMillis() - startTime);
        int stepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
        int retryCount = CodeGenWorkflowState.retryCount(state);
        String failureStage = "";
        String failureFingerprint = "";
        int sameFailureCount = 0;
        if (!buildResult.success()) {
            // 构建失败后既要允许回修，也要记住“是不是同一个错误反复出现”，供路由层止损。
            retryCount++;
            failureStage = "build";
            failureFingerprint = normalizeFailureFingerprint(buildResult.message());
            sameFailureCount = nextSameFailureCount(state, failureStage, failureFingerprint);
        }
        String displayText = buildResult.success()
                ? "\n\n### STEP " + stepNo + "：构建项目\n\n- 预览已准备就绪\n\n"
                : "\n\n### STEP " + stepNo + "：构建项目\n\n- 构建失败：" + buildResult.message() + "\n\n";
        WorkflowStreamEvent event = WorkflowStreamEvent.buildStatus(
                CodeGenWorkflowState.appId(state),
                state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                "vue_project_builder",
                stepNo,
                displayText,
                Map.of("success", buildResult.success(), "message", buildResult.message())
        );
        Map<String, Object> result = new HashMap<>();
        result.put(CodeGenWorkflowState.BUILD_RESULT_DIR, buildResultDir);
        result.put(CodeGenWorkflowState.BUILD_SUCCESS, buildResult.success());
        result.put(CodeGenWorkflowState.BUILD_ERROR_MESSAGE, buildResult.success() ? "" : buildResult.message());
        result.put(CodeGenWorkflowState.RETRY_COUNT, retryCount);
        result.put(CodeGenWorkflowState.LAST_FAILURE_STAGE, failureStage);
        result.put(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT, failureFingerprint);
        result.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, sameFailureCount);
        result.put(CodeGenWorkflowState.CURRENT_STEP, "Vue 项目构建");
        result.put(CodeGenWorkflowState.CURRENT_STEP_NO, stepNo);
        result.put(CodeGenWorkflowState.WORKFLOW_EVENTS, List.of(event));
        return result;
    }

    private String normalizeFailureFingerprint(String message) {
        if (message == null) {
            return "build:unknown";
        }
        return message
                .replaceAll("/Users/[^\\s]+", "<path>")
                .replaceAll("vue_project_\\d+", "vue_project_<id>")
                .replaceAll("\\d{2,}", "<n>")
                .trim();
    }

    private int nextSameFailureCount(OverAllState state, String failureStage, String failureFingerprint) {
        if (failureStage.equals(CodeGenWorkflowState.lastFailureStage(state))
                && failureFingerprint.equals(CodeGenWorkflowState.lastFailureFingerprint(state))) {
            return CodeGenWorkflowState.sameFailureCount(state) + 1;
        }
        return 1;
    }
}
