package io.github.sceneryj.lingforgeai.ai.tools;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 记录当前应用工具执行模式。
 *
 * <p>ToolContext 对自定义 metadata 的透传不稳定，因此用 appId 做服务端侧模式登记，
 * 确保增量/可视化修改时工具层能做硬约束。</p>
 */
@Component
public class ToolExecutionModeRegistry {

    private final Map<Long, Boolean> incrementalModes = new ConcurrentHashMap<>();

    public void setIncrementalMode(Long appId, boolean incrementalMode) {
        if (appId != null && appId > 0) {
            incrementalModes.put(appId, incrementalMode);
        }
    }

    public boolean isIncrementalMode(Long appId) {
        return appId != null && Boolean.TRUE.equals(incrementalModes.get(appId));
    }

    public void clear(Long appId) {
        if (appId != null) {
            incrementalModes.remove(appId);
        }
    }
}
