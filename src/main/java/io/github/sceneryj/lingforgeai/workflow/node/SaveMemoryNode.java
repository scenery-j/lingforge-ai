package io.github.sceneryj.lingforgeai.workflow.node;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.NodeActionWithConfig;
import com.alibaba.cloud.ai.graph.store.Store;
import com.alibaba.cloud.ai.graph.store.StoreItem;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 保存记忆节点。
 *
 * <p>代码生成后将规划结果提炼为长期记忆（项目摘要、设计决策），检测用户偏好并保存到 Store。
 */
@Slf4j
public class SaveMemoryNode implements NodeActionWithConfig {

    private final ChatModel chatModel;

    public SaveMemoryNode(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state, RunnableConfig config) {
        Long appId = CodeGenWorkflowState.appId(state);
        if (appId == null) return Map.of();

        Store store = config.store();
        if (store == null) {
            log.info("SaveMemory: Store 不可用，跳过记忆持久化，appId={}", appId);
            return Map.of();
        }

        String intent = CodeGenWorkflowState.intent(state);
        List<String> ns = List.of("app", String.valueOf(appId));

        if ("code_generation".equals(intent)) {
            String plan = CodeGenWorkflowState.plan(state);
            if (StrUtil.isNotBlank(plan)) {
                updateSummary(store, ns, plan);
                updateDecisions(store, ns, plan);
            }
            String buildError = CodeGenWorkflowState.buildErrorMessage(state);
            if (StrUtil.isNotBlank(buildError)) {
                saveItem(store, ns, "known_issues", "issues", StrUtil.maxLength(buildError, 2000));
            }
        }

        detectPreferences(store, ns, CodeGenWorkflowState.originalPrompt(state));
        log.info("SaveMemory 完成，appId={}, intent={}", appId, intent);
        return Map.of(CodeGenWorkflowState.CURRENT_STEP, "保存项目记忆");
    }

    private void updateSummary(Store store, List<String> ns, String plan) {
        try {
            String summary = callModel("从以下技术方案中提炼一句话项目摘要，不超过100字。只输出摘要。",
                    StrUtil.maxLength(plan, 2000));
            if (StrUtil.isNotBlank(summary)) {
                saveItem(store, ns, "project_summary", "summary", summary);
            }
        } catch (Exception e) {
            log.warn("更新项目摘要失败，error={}", e.getMessage());
        }
    }

    private void updateDecisions(Store store, List<String> ns, String plan) {
        try {
            String decisions = callModel("从以下方案中提取关键技术决策，每行一个，不超过10行。",
                    StrUtil.maxLength(plan, 2000));
            if (StrUtil.isNotBlank(decisions)) {
                saveItem(store, ns, "design_decisions", "decisions", decisions);
            }
        } catch (Exception e) {
            log.warn("更新设计决策失败，error={}", e.getMessage());
        }
    }

    private void detectPreferences(Store store, List<String> ns, String message) {
        try {
            String result = callModel(
                    "你是用户偏好提取器。如果用户消息中包含个人偏好（风格偏好、技术偏好等），输出JSON格式 {\"prefs\": {\"key\": \"value\"}}。如果不包含偏好，输出 {\"prefs\": {}}。只输出JSON，不要其他内容。",
                    message);
            if (StrUtil.isNotBlank(result) && result.contains("{")) {
                int start = result.indexOf("{");
                int end = result.lastIndexOf("}");
                if (end > start) {
                    String json = result.substring(start, end + 1);
                    Map<String, Object> parsed = cn.hutool.json.JSONUtil.parseObj(json);
                    Object prefsObj = parsed.get("prefs");
                    if (prefsObj instanceof Map<?, ?> prefs && !prefs.isEmpty()) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> prefMap = (Map<String, Object>) prefs;
                        store.putItem(StoreItem.of(ns, "user_prefs", new HashMap<>(prefMap)));
                        log.info("更新用户偏好，appId={}, prefs={}", ns.get(1), prefMap);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("检测用户偏好失败，error={}", e.getMessage());
        }
    }

    private void saveItem(Store store, List<String> ns, String key, String dataKey, String value) {
        Map<String, Object> data = new HashMap<>();
        data.put(dataKey, value);
        store.putItem(StoreItem.of(ns, key, data));
    }

    private String callModel(String systemPrompt, String userPrompt) {
        try {
            ChatResponse response = chatModel.call(new Prompt(List.of(
                    new SystemMessage(systemPrompt),
                    new UserMessage(userPrompt)
            )));
            return response == null || response.getResult() == null
                    ? "" : StrUtil.blankToDefault(response.getResult().getOutput().getText(), "");
        } catch (Exception e) {
            log.warn("调用模型失败，error={}", e.getMessage());
            return "";
        }
    }
}
