package io.github.sceneryj.lingforgeai.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import cn.hutool.core.util.StrUtil;
import io.github.sceneryj.lingforgeai.constant.AppConstant;
import io.github.sceneryj.lingforgeai.core.AiCodeGeneratorFacade;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowState;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import io.github.sceneryj.lingforgeai.workflow.model.QualityResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import reactor.core.publisher.Flux;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 调用现有 ReactAgent 代码生成门面。
 */
@Slf4j
public class ReactAgentCodeGenerateNode implements NodeAction {

    private final AiCodeGeneratorFacade aiCodeGeneratorFacade;

    public ReactAgentCodeGenerateNode(AiCodeGeneratorFacade aiCodeGeneratorFacade) {
        this.aiCodeGeneratorFacade = aiCodeGeneratorFacade;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        Long appId = CodeGenWorkflowState.appId(state);
        CodeGenTypeEnum codeGenType = CodeGenWorkflowState.codeGenType(state);
        if (appId == null || codeGenType == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "工作流生成参数不完整");
        }
        String runId = CodeGenWorkflowState.runId(state);
        String userMessage = buildUserMessage(state);
        boolean incrementalMode = isIncrementalMode(state);
        log.info("工作流开始生成代码，runId={}, appId={}, codeGenType={}, incrementalMode={}",
                runId, appId, codeGenType.getValue(), incrementalMode);
        String generatedCodeDir = AppConstant.CODE_OUTPUT_ROOT_DIR + File.separator + codeGenType.getValue() + "_" + appId;
        WorkflowStreamEvent startEvent = WorkflowStreamEvent.step(
                appId,
                codeGenType.getValue(),
                "code_generator",
                CodeGenWorkflowState.currentStepNo(state) + 1,
                "生成项目代码",
                Map.of("codeGenType", codeGenType.getValue())
        );
        StringBuilder aiMessageBuilder = new StringBuilder();
        Flux<Object> generationStream = Flux.concat(
                        Flux.just(startEvent),
                        aiCodeGeneratorFacade.generateAndSaveCodeEventStream(userMessage, codeGenType, appId, incrementalMode)
                                .doOnNext(event -> appendAiMessage(aiMessageBuilder, event))
                                .onErrorResume(error -> {
                                    String message = "AI 生成流中断，继续检查已生成文件并尝试构建修复：" + simplifyError(error);
                                    log.warn("工作流代码生成流中断，将继续进入质量/构建检查，runId={}, appId={}, error={}",
                                            runId, appId, simplifyError(error), error);
                                    aiMessageBuilder.append(message).append("\n\n");
                                    return Flux.just(WorkflowStreamEvent.warning(
                                            appId,
                                            codeGenType.getValue(),
                                            "code_generator",
                                            CodeGenWorkflowState.currentStepNo(state) + 1,
                                            message,
                                            Map.of("error", simplifyError(error), "continueToBuild", true)
                                    ));
                                })
                                .cast(Object.class)
                )
                .doOnComplete(() -> log.info("工作流代码生成完成，runId={}, generatedCodeDir={}", runId, generatedCodeDir))
                .concatWith(Flux.defer(() -> Flux.just(Map.of(
                        CodeGenWorkflowState.MESSAGES,
                        List.of(new AssistantMessage(buildAssistantMemory(aiMessageBuilder)))
                ))));
        Map<String, Object> result = new HashMap<>();
        result.put(CodeGenWorkflowState.GENERATED_CODE_DIR, generatedCodeDir);
        result.put(CodeGenWorkflowState.BUILD_SUCCESS, true);
        result.put(CodeGenWorkflowState.BUILD_ERROR_MESSAGE, "");
        result.put(CodeGenWorkflowState.CURRENT_STEP, "ReactAgent 代码生成");
        result.put(CodeGenWorkflowState.CURRENT_STEP_NO, CodeGenWorkflowState.currentStepNo(state) + 1);
        result.put(CodeGenWorkflowState.GENERATION_STREAM, generationStream);
        return result;
    }

    private String buildUserMessage(OverAllState state) {
        String requirements = CodeGenWorkflowState.requirements(state);
        String plan = CodeGenWorkflowState.plan(state);
        String designDecisions = CodeGenWorkflowState.designDecisions(state);
        String projectSummary = CodeGenWorkflowState.projectSummary(state);

        QualityResult qualityResult = CodeGenWorkflowState.qualityResult(state);
        String buildErrorMessage = CodeGenWorkflowState.buildErrorMessage(state);
        boolean hasQualityIssue = qualityResult != null && !qualityResult.passed();
        boolean hasBuildError = StrUtil.isNotBlank(buildErrorMessage);

        StringBuilder builder = new StringBuilder();

        // 项目上下文
        if (StrUtil.isNotBlank(projectSummary)) {
            builder.append("## 当前项目\n").append(projectSummary).append("\n\n");
        }
        if (StrUtil.isNotBlank(designDecisions)) {
            builder.append("## 已有设计决策\n").append(designDecisions).append("\n\n");
        }

        // 本轮需求与方案
        if (StrUtil.isNotBlank(requirements)) {
            builder.append("## 需求分析\n").append(requirements).append("\n\n");
        }
        if (StrUtil.isNotBlank(plan)) {
            builder.append("## 技术方案\n").append(plan).append("\n\n");
        }

        // 对话历史
        builder.append(buildConversationContext(state));

        // 重试信息
        if (hasQualityIssue) {
            builder.append("\n\n## 上次代码质量问题\n");
            qualityResult.getErrors().forEach(e -> builder.append("- ").append(e).append("\n"));
        }
        if (hasBuildError) {
            builder.append("\n\n## 上次构建失败，请修复\n```text\n")
                    .append(buildErrorMessage).append("\n```\n");
            builder.append("优先修复构建错误（导入、路径、语法），修复后确保代码完整可运行。\n");
        }
        if (hasQualityIssue && qualityResult.getSuggestions() != null) {
            qualityResult.getSuggestions().forEach(s -> builder.append("- ").append(s).append("\n"));
        }
        appendVisualEditConstraints(builder, CodeGenWorkflowState.originalPrompt(state));

        String result = builder.toString();
        if (StrUtil.isBlank(result)) {
            result = CodeGenWorkflowState.originalPrompt(state);
        }
        return result;
    }

    private String buildConversationContext(OverAllState state) {
        List<Message> messages = CodeGenWorkflowState.messages(state);
        String originalPrompt = CodeGenWorkflowState.originalPrompt(state);
        String businessContext = CodeGenWorkflowState.businessContext(state);
        if (messages.isEmpty()) {
            return originalPrompt;
        }
        StringBuilder builder = new StringBuilder();
        builder.append("你正在和用户连续迭代同一个应用，请基于以下同应用对话上下文理解本轮需求。\n\n");
        if (StrUtil.isNotBlank(businessContext)) {
            builder.append("## 业务对话历史和本轮需求\n")
                    .append(businessContext)
                    .append("\n");
        }
        builder.append("## 同应用历史对话\n");
        int start = Math.max(0, messages.size() - 12);
        for (int i = start; i < messages.size(); i++) {
            Message message = messages.get(i);
            String text = StrUtil.trim(message.getText());
            if (StrUtil.isBlank(text)) {
                continue;
            }
            String role = message.getMessageType() == MessageType.USER ? "用户" : "AI";
            builder.append("\n### ").append(role).append("\n")
                    .append(text)
                    .append("\n");
        }
        builder.append("\n## 本轮用户需求\n")
                .append(originalPrompt)
                .append("\n\n请优先把本轮需求理解为对当前应用的增量修改；只有用户明确要求重做时，才整体重建。")
                .append("\n如果用户要求回退、恢复或提到\"该修改\"，必须结合业务对话历史定位具体变更。");
        return builder.toString();
    }

    private boolean isIncrementalMode(OverAllState state) {
        String originalPrompt = CodeGenWorkflowState.originalPrompt(state);
        if (StrUtil.contains(originalPrompt, "选中元素信息")
                || StrUtil.contains(originalPrompt, "源码位置")
                || StrUtil.contains(originalPrompt, "修改")
                || StrUtil.contains(originalPrompt, "改为")
                || StrUtil.contains(originalPrompt, "改成")) {
            return true;
        }
        return CodeGenWorkflowState.messages(state).stream()
                .anyMatch(message -> message.getMessageType() == MessageType.ASSISTANT
                        && StrUtil.contains(message.getText(), "本轮生成已完成"));
    }

    private void appendVisualEditConstraints(StringBuilder builder, String originalPrompt) {
        if (!StrUtil.contains(originalPrompt, "选中元素信息")) {
            return;
        }
        builder.append("\n\n## 可视化修改强约束\n")
                .append("- 本轮是用户在预览页选中元素后的局部修改，只围绕该元素定位最小影响文件。\n")
                .append("- 如果选中元素信息包含“源码位置”（data-loc，例如 src/pages/Home.vue:75），必须优先使用 readFileRange 读取该文件行号附近源码。\n")
                .append("- 使用源码位置时，必须校验附近代码是否匹配标签、class 或当前内容；不匹配时再使用 readDir/readFile 回退定位。\n")
                .append("- 可以内部使用 readDir/readFile/readFileRange 查找页面和组件，但不要重写整个项目。\n")
                .append("- 优先使用 modifyFile 修改已有组件或页面；只有确实缺少文件时才 writeFile 创建新文件。\n")
                .append("- 禁止修改 package.json、vite.config.js、index.html、src/main.js、src/App.vue 等基础工程文件，除非用户明确要求重建工程。\n")
                .append("- 禁止为了可视化埋点修改用户源码或手写 data-loc；data-loc 只由平台预览构建产物注入。\n")
                .append("- 不要改动与选中元素无关的布局、样式、功能或文案。\n");
    }

    private void appendAiMessage(StringBuilder builder, WorkflowStreamEvent event) {
        if (event == null || !event.persistable()) {
            return;
        }
        if ("generation_done".equals(event.eventType())) {
            return;
        }
        String text = StrUtil.trim(event.displayText());
        if (StrUtil.isBlank(text)) {
            return;
        }
        builder.append(text).append("\n\n");
    }

    private String buildAssistantMemory(StringBuilder builder) {
        String text = StrUtil.trim(builder.toString());
        if (StrUtil.isBlank(text)) {
            return "本轮生成已完成。";
        }
        int maxLength = 12000;
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(text.length() - maxLength);
    }

    private String simplifyError(Throwable error) {
        if (error == null || StrUtil.isBlank(error.getMessage())) {
            return "未知错误";
        }
        return error.getMessage();
    }
}
