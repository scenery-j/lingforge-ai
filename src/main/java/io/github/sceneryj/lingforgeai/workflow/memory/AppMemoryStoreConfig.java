package io.github.sceneryj.lingforgeai.workflow.memory;

import com.alibaba.cloud.ai.graph.store.stores.MemoryStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 长期记忆存储配置。
 *
 * <p>当前使用 MemoryStore（内存），重启后丢失。
 */
@Configuration
public class AppMemoryStoreConfig {

    @Bean
    public MemoryStore appLongTermMemoryStore() {
        return new MemoryStore();
    }

    @Bean
    public AppMemoryStore appMemoryStore(MemoryStore appLongTermMemoryStore) {
        return new AppMemoryStore(appLongTermMemoryStore);
    }
}
