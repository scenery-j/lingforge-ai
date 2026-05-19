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
        VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectWithResult(generatedCodeDir, false);
        String buildResultDir = buildResult.success()
                ? generatedCodeDir + File.separator + "dist"
                : generatedCodeDir;
        log.info("工作流 Vue 构建完成，runId={}, success={}", runId, buildResult.success());
        int stepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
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
        result.put(CodeGenWorkflowState.CURRENT_STEP, "Vue 项目构建");
        result.put(CodeGenWorkflowState.CURRENT_STEP_NO, stepNo);
        result.put(CodeGenWorkflowState.WORKFLOW_EVENTS, List.of(event));
        return result;
    }
}
