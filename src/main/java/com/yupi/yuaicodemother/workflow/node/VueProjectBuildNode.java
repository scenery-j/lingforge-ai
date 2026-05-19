package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.core.builder.VueProjectBuilder;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowEventPublisher;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.Map;

/**
 * 构建 Vue 项目。
 */
@Slf4j
public class VueProjectBuildNode implements NodeAction {

    private final VueProjectBuilder vueProjectBuilder;
    private final CodeGenWorkflowEventPublisher eventPublisher;

    public VueProjectBuildNode(VueProjectBuilder vueProjectBuilder,
                               CodeGenWorkflowEventPublisher eventPublisher) {
        this.vueProjectBuilder = vueProjectBuilder;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String runId = CodeGenWorkflowState.runId(state);
        String generatedCodeDir = state.value(CodeGenWorkflowState.GENERATED_CODE_DIR, "");
        eventPublisher.emit(runId, "\n\n[构建项目] 正在安装依赖并生成预览...\n\n");
        VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectWithResult(generatedCodeDir, false);
        String chunk = buildResult.success()
                ? "\n\n[构建项目] 预览已准备就绪\n\n"
                : "\n\n[构建项目] 构建失败：" + buildResult.message() + "\n\n";
        eventPublisher.emit(runId, chunk);
        String buildResultDir = buildResult.success()
                ? generatedCodeDir + File.separator + "dist"
                : generatedCodeDir;
        log.info("工作流 Vue 构建完成，runId={}, success={}", runId, buildResult.success());
        return Map.of(
                CodeGenWorkflowState.BUILD_RESULT_DIR, buildResultDir,
                CodeGenWorkflowState.CURRENT_STEP, "Vue 项目构建"
        );
    }
}
