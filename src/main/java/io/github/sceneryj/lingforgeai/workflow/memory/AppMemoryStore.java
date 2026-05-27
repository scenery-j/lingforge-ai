package io.github.sceneryj.lingforgeai.workflow.memory;

import com.alibaba.cloud.ai.graph.store.Store;
import com.alibaba.cloud.ai.graph.store.StoreItem;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 应用长期记忆存储封装。
 *
 * <p>命名空间约定：["app", "{appId}"]，keys 为业务含义的标识。
 */
public class AppMemoryStore {

    private final Store store;

    public static final String KEY_USER_PREFS = "user_prefs";
    public static final String KEY_PROJECT_SUMMARY = "project_summary";
    public static final String KEY_DESIGN_DECISIONS = "design_decisions";
    public static final String KEY_KNOWN_ISSUES = "known_issues";

    public AppMemoryStore(Store store) {
        this.store = store;
    }

    public Store store() {
        return store;
    }

    private List<String> namespace(Long appId) {
        return List.of("app", String.valueOf(appId));
    }

    public Map<String, Object> loadUserPreferences(Long appId) {
        return getItem(appId, KEY_USER_PREFS)
                .map(StoreItem::getValue)
                .orElseGet(Map::of);
    }

    public String loadProjectSummary(Long appId) {
        return getItem(appId, KEY_PROJECT_SUMMARY)
                .map(item -> String.valueOf(item.getValue().getOrDefault("summary", "")))
                .orElse("");
    }

    public String loadDesignDecisions(Long appId) {
        return getItem(appId, KEY_DESIGN_DECISIONS)
                .map(item -> String.valueOf(item.getValue().getOrDefault("decisions", "")))
                .orElse("");
    }

    public String loadKnownIssues(Long appId) {
        return getItem(appId, KEY_KNOWN_ISSUES)
                .map(item -> String.valueOf(item.getValue().getOrDefault("issues", "")))
                .orElse("");
    }

    public void saveUserPreferences(Long appId, Map<String, Object> preferences) {
        store.putItem(StoreItem.of(namespace(appId), KEY_USER_PREFS, new HashMap<>(preferences)));
    }

    public void saveProjectSummary(Long appId, String summary) {
        Map<String, Object> data = new HashMap<>();
        data.put("summary", summary);
        store.putItem(StoreItem.of(namespace(appId), KEY_PROJECT_SUMMARY, data));
    }

    public void saveDesignDecisions(Long appId, String decisions) {
        Map<String, Object> data = new HashMap<>();
        data.put("decisions", decisions);
        store.putItem(StoreItem.of(namespace(appId), KEY_DESIGN_DECISIONS, data));
    }

    public void saveKnownIssues(Long appId, String issues) {
        Map<String, Object> data = new HashMap<>();
        data.put("issues", issues);
        store.putItem(StoreItem.of(namespace(appId), KEY_KNOWN_ISSUES, data));
    }

    private Optional<StoreItem> getItem(Long appId, String key) {
        return store.getItem(namespace(appId), key);
    }
}
