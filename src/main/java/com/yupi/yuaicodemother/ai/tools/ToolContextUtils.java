package com.yupi.yuaicodemother.ai.tools;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import org.springframework.ai.chat.model.ToolContext;

import java.util.Map;

/**
 * Spring AI 工具上下文工具类。
 */
public final class ToolContextUtils {

    public static final String APP_ID_KEY = "appId";

    private ToolContextUtils() {
    }

    public static Long getAppId(ToolContext toolContext) {
        if (toolContext == null || toolContext.getContext() == null) {
            throw new IllegalArgumentException("工具上下文缺少 appId");
        }
        Map<String, Object> context = toolContext.getContext();
        Object appId = context.get(APP_ID_KEY);
        if (appId == null && context.get("config") instanceof RunnableConfig config) {
            appId = config.metadata(APP_ID_KEY).orElse(null);
        }
        if (appId instanceof Long value) {
            return value;
        }
        if (appId instanceof Number value) {
            return value.longValue();
        }
        if (appId instanceof String value) {
            return Long.parseLong(value);
        }
        throw new IllegalArgumentException("工具上下文 appId 无效: " + appId);
    }
}
