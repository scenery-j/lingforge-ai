package io.github.sceneryj.lingforgeai.workflow.node;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.NodeActionWithConfig;
import com.alibaba.cloud.ai.graph.store.StoreItem;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowState;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 从长期记忆加载上下文到 Graph state。
 *
 * <p>实现 NodeActionWithConfig 以通过 config.store() 访问 Store。
 */
@Slf4j
public class LoadMemoryNode implements NodeActionWithConfig {

    private static final int MAX_MESSAGES = 30;
    private static final String NAMESPACE_PREFIX = "app";

    @Override
    public Map<String, Object> apply(OverAllState state, RunnableConfig config) {
        Long appId = CodeGenWorkflowState.appId(state);
        if (appId == null) {
            return Map.of();
        }
        List<String> ns = List.of(NAMESPACE_PREFIX, String.valueOf(appId));
        Map<String, Object> preferences = loadFromStore(config, ns, "user_prefs", Map.of());
        String projectSummary = loadStringFromStore(config, ns, "project_summary", "summary", "");
        String designDecisions = loadStringFromStore(config, ns, "design_decisions", "decisions", "");
        String knownIssues = loadStringFromStore(config, ns, "known_issues", "issues", "");

        var messages = deduplicateConsecutiveMessages(CodeGenWorkflowState.messages(state));
        if (messages.size() > MAX_MESSAGES) {
            messages = messages.subList(messages.size() - MAX_MESSAGES, messages.size());
        }

        log.info("LoadMemory 完成，appId={}, messagesCount={}, hasSummary={}",
                appId, messages.size(), !projectSummary.isEmpty());
        String summary = String.format(
                "已载入 %d 条对话上下文；项目摘要：%s；设计决策：%s；已知问题：%s。",
                messages.size(),
                projectSummary.isBlank() ? "暂无" : StrUtil.maxLength(projectSummary, 60),
                designDecisions.isBlank() ? "暂无" : StrUtil.maxLength(designDecisions, 60),
                knownIssues.isBlank() ? "暂无" : StrUtil.maxLength(knownIssues, 60)
        );
        int stepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
        WorkflowStreamEvent stepEvent = WorkflowStreamEvent.step(
                appId,
                state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                "load_memory",
                stepNo,
                "加载项目上下文",
                Map.of()
        );
        Flux<Object> generationStream = Flux.just(
                stepEvent,
                WorkflowStreamEvent.stepDetail(
                        appId,
                        state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                        "load_memory",
                        stepNo,
                        summary
                )
        ).cast(Object.class);
        Map<String, Object> result = new HashMap<>();
        result.put(CodeGenWorkflowState.USER_PREFERENCES, preferences);
        result.put(CodeGenWorkflowState.PROJECT_SUMMARY, projectSummary);
        result.put(CodeGenWorkflowState.DESIGN_DECISIONS, designDecisions);
        result.put(CodeGenWorkflowState.KNOWN_ISSUES, knownIssues);
        result.put(CodeGenWorkflowState.MESSAGES, messages);
        result.put(CodeGenWorkflowState.CURRENT_STEP, "加载项目上下文");
        result.put(CodeGenWorkflowState.CURRENT_STEP_NO, stepNo);
        result.put(CodeGenWorkflowState.GENERATION_STREAM, generationStream);
        return result;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadFromStore(RunnableConfig config, List<String> ns, String key, Map<String, Object> defaultVal) {
        try {
            var store = config.store();
            if (store != null) {
                return store.getItem(ns, key)
                        .map(StoreItem::getValue)
                        .orElse(defaultVal);
            }
        } catch (Exception e) {
            log.warn("从 Store 加载失败, key={}, error={}", key, e.getMessage());
        }
        return defaultVal;
    }

    private String loadStringFromStore(RunnableConfig config, List<String> ns, String storeKey, String dataKey, String defaultVal) {
        try {
            var store = config.store();
            if (store != null) {
                return store.getItem(ns, storeKey)
                        .map(item -> String.valueOf(item.getValue().getOrDefault(dataKey, defaultVal)))
                        .orElse(defaultVal);
            }
        } catch (Exception e) {
            log.warn("从 Store 加载失败, storeKey={}, error={}", storeKey, e.getMessage());
        }
        return defaultVal;
    }

    private List<Message> deduplicateConsecutiveMessages(List<Message> messages) {
        if (messages == null || messages.size() <= 1) {
            return messages == null ? List.of() : messages;
        }
        java.util.ArrayList<Message> result = new java.util.ArrayList<>();
        Message previous = null;
        for (Message message : messages) {
            if (message == null) {
                continue;
            }
            if (previous != null
                    && previous.getMessageType() == message.getMessageType()
                    && java.util.Objects.equals(previous.getText(), message.getText())) {
                continue;
            }
            result.add(message);
            previous = message;
        }
        return result;
    }
}
