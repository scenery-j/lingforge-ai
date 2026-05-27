package io.github.sceneryj.lingforgeai.workflow;

import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.KeyStrategyFactory;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.state.strategy.AppendStrategy;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.model.QualityResult;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统一聊天代码生成工作流状态键定义和类型化读写工具。
 *
 * <p>状态分为两类：
 * <ul>
 *   <li>持久状态（ReplaceStrategy）：单值覆盖</li>
 *   <li>累积状态（AppendStrategy）：追加，如 messages 对话历史</li>
 * </ul>
 */
public final class CodeGenWorkflowState {

    // ── 基础标识 ──
    public static final String RUN_ID = "runId";
    public static final String APP_ID = "appId";
    public static final String CODE_GEN_TYPE = "codeGenType";

    // ── 用户输入 ──
    public static final String ORIGINAL_PROMPT = "originalPrompt";
    public static final String MESSAGES = "messages";

    // ── 意图与上下文 ──
    public static final String INTENT = "intent";
    public static final String BUSINESS_CONTEXT = "businessContext";

    // ── 长期记忆（从 Store 加载） ──
    public static final String USER_PREFERENCES = "userPreferences";
    public static final String PROJECT_SUMMARY = "projectSummary";
    public static final String DESIGN_DECISIONS = "designDecisions";
    public static final String KNOWN_ISSUES = "knownIssues";

    // ── 需求分析 → 规划 → 生成 ──
    public static final String REQUIREMENTS = "requirements";
    public static final String PLAN = "plan";
    public static final String GENERATED_CODE_DIR = "generatedCodeDir";
    public static final String GENERATION_STREAM = "generationStream";

    // ── 构建 ──
    public static final String BUILD_RESULT_DIR = "buildResultDir";
    public static final String BUILD_SUCCESS = "buildSuccess";
    public static final String BUILD_ERROR_MESSAGE = "buildErrorMessage";

    // ── 质量与重试 ──
    public static final String QUALITY_RESULT = "qualityResult";
    public static final String RETRY_COUNT = "retryCount";
    public static final String LAST_FAILURE_STAGE = "lastFailureStage";
    public static final String LAST_FAILURE_FINGERPRINT = "lastFailureFingerprint";
    public static final String SAME_FAILURE_COUNT = "sameFailureCount";
    public static final String ERROR_MESSAGE = "errorMessage";

    // ── 前端进度 ──
    public static final String CURRENT_STEP = "currentStep";
    public static final String CURRENT_STEP_NO = "currentStepNo";
    public static final String WORKFLOW_EVENTS = "workflowEvents";

    // ── 重试限制 ──
    public static final int MAX_RETRY_COUNT = 2;

    private CodeGenWorkflowState() {
    }

    public static KeyStrategyFactory keyStrategyFactory() {
        return () -> {
            HashMap<String, KeyStrategy> strategies = new HashMap<>();
            strategies.put(MESSAGES, new AppendStrategy());
            for (String key : List.of(
                    RUN_ID, APP_ID, ORIGINAL_PROMPT, CODE_GEN_TYPE,
                    INTENT, BUSINESS_CONTEXT,
                    USER_PREFERENCES, PROJECT_SUMMARY, DESIGN_DECISIONS, KNOWN_ISSUES,
                    REQUIREMENTS, PLAN,
                    GENERATED_CODE_DIR, BUILD_RESULT_DIR, BUILD_SUCCESS, BUILD_ERROR_MESSAGE,
                    QUALITY_RESULT, RETRY_COUNT,
                    LAST_FAILURE_STAGE, LAST_FAILURE_FINGERPRINT, SAME_FAILURE_COUNT,
                    ERROR_MESSAGE, CURRENT_STEP, CURRENT_STEP_NO, WORKFLOW_EVENTS, GENERATION_STREAM
            )) {
                strategies.put(key, new ReplaceStrategy());
            }
            return strategies;
        };
    }

    public static Map<String, Object> initialState(String runId,
                                                   Long appId,
                                                   String originalPrompt,
                                                   CodeGenTypeEnum codeGenType) {
        Map<String, Object> state = new HashMap<>();
        state.put(RUN_ID, runId);
        state.put(APP_ID, appId);
        state.put(ORIGINAL_PROMPT, originalPrompt);
        state.put(CODE_GEN_TYPE, codeGenType.getValue());
        state.put(INTENT, "");
        state.put(BUSINESS_CONTEXT, "");
        state.put(USER_PREFERENCES, Map.of());
        state.put(PROJECT_SUMMARY, "");
        state.put(DESIGN_DECISIONS, "");
        state.put(KNOWN_ISSUES, "");
        state.put(REQUIREMENTS, "");
        state.put(PLAN, "");
        state.put(GENERATED_CODE_DIR, "");
        state.put(BUILD_RESULT_DIR, "");
        state.put(BUILD_SUCCESS, true);
        state.put(BUILD_ERROR_MESSAGE, "");
        state.put(QUALITY_RESULT, QualityResult.pass());
        state.put(RETRY_COUNT, 0);
        state.put(LAST_FAILURE_STAGE, "");
        state.put(LAST_FAILURE_FINGERPRINT, "");
        state.put(SAME_FAILURE_COUNT, 0);
        state.put(ERROR_MESSAGE, "");
        state.put(WORKFLOW_EVENTS, List.of());
        state.put(MESSAGES, List.of(new UserMessage(originalPrompt)));
        state.put(CURRENT_STEP, "初始化");
        state.put(CURRENT_STEP_NO, 0);
        return state;
    }

    // ── 类型安全读取方法 ──

    public static Long appId(OverAllState state) {
        Object value = state.value(APP_ID, Object.class).orElse(null);
        if (value instanceof Number number) return number.longValue();
        if (value instanceof String text) return Long.parseLong(text);
        return null;
    }

    public static String runId(OverAllState state) {
        return state.value(RUN_ID, "");
    }

    public static String originalPrompt(OverAllState state) {
        return state.value(ORIGINAL_PROMPT, "");
    }

    public static String intent(OverAllState state) {
        return state.value(INTENT, "");
    }

    public static String businessContext(OverAllState state) {
        return state.value(BUSINESS_CONTEXT, "");
    }

    public static String requirements(OverAllState state) {
        return state.value(REQUIREMENTS, "");
    }

    public static String plan(OverAllState state) {
        return state.value(PLAN, "");
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> userPreferences(OverAllState state) {
        return (Map<String, Object>) state.value(USER_PREFERENCES, Map.class).orElse(Map.of());
    }

    public static String projectSummary(OverAllState state) {
        return state.value(PROJECT_SUMMARY, "");
    }

    public static String designDecisions(OverAllState state) {
        return state.value(DESIGN_DECISIONS, "");
    }

    public static String knownIssues(OverAllState state) {
        return state.value(KNOWN_ISSUES, "");
    }

    @SuppressWarnings("unchecked")
    public static List<Message> messages(OverAllState state) {
        Object value = state.data().get(MESSAGES);
        if (!(value instanceof List<?> values)) return List.of();
        return values.stream()
                .filter(Message.class::isInstance)
                .map(Message.class::cast)
                .toList();
    }

    public static CodeGenTypeEnum codeGenType(OverAllState state) {
        return CodeGenTypeEnum.getEnumByValue(state.value(CODE_GEN_TYPE, ""));
    }

    public static int retryCount(OverAllState state) {
        Object value = state.value(RETRY_COUNT, Object.class).orElse(0);
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String text) return Integer.parseInt(text);
        return 0;
    }

    public static int currentStepNo(OverAllState state) {
        Object value = state.value(CURRENT_STEP_NO, Object.class).orElse(0);
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String text) return Integer.parseInt(text);
        return 0;
    }

    public static QualityResult qualityResult(OverAllState state) {
        return state.value(QUALITY_RESULT, QualityResult.class).orElse(null);
    }

    public static boolean buildSuccess(OverAllState state) {
        Object value = state.value(BUILD_SUCCESS, Object.class).orElse(Boolean.TRUE);
        if (value instanceof Boolean bool) return bool;
        if (value instanceof String text) return Boolean.parseBoolean(text);
        return true;
    }

    public static String buildErrorMessage(OverAllState state) {
        return state.value(BUILD_ERROR_MESSAGE, "");
    }

    public static String lastFailureStage(OverAllState state) {
        return state.value(LAST_FAILURE_STAGE, "");
    }

    public static String lastFailureFingerprint(OverAllState state) {
        return state.value(LAST_FAILURE_FINGERPRINT, "");
    }

    public static int sameFailureCount(OverAllState state) {
        Object value = state.value(SAME_FAILURE_COUNT, Object.class).orElse(0);
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String text) return Integer.parseInt(text);
        return 0;
    }

    // ── 辅助方法 ──

    public static int nextSameFailureCount(OverAllState state, String failureStage, String failureFingerprint) {
        if (failureStage.equals(lastFailureStage(state))
                && failureFingerprint.equals(lastFailureFingerprint(state))) {
            return sameFailureCount(state) + 1;
        }
        return 1;
    }

    public static Map<String, Object> stepEvent(OverAllState state, String node, String title) {
        int stepNo = currentStepNo(state) + 1;
        Map<String, Object> payload = new HashMap<>();
        payload.put("title", title);
        WorkflowStreamEvent event = WorkflowStreamEvent.step(
                appId(state),
                state.value(CODE_GEN_TYPE, ""),
                node,
                stepNo,
                title,
                payload
        );
        return Map.of(
                CURRENT_STEP, title,
                CURRENT_STEP_NO, stepNo,
                WORKFLOW_EVENTS, List.of(event)
        );
    }
}
