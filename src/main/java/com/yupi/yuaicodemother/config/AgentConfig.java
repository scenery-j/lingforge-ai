package com.yupi.yuaicodemother.config;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.redis.RedisSaver;
import com.yupi.yuaicodemother.ai.tools.FileDeleteTool;
import com.yupi.yuaicodemother.ai.tools.FileDirReadTool;
import com.yupi.yuaicodemother.ai.tools.FileModifyTool;
import com.yupi.yuaicodemother.ai.tools.FileReadTool;
import com.yupi.yuaicodemother.ai.tools.FileWriteTool;
import org.redisson.api.RedissonClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Spring AI Alibaba ReactAgent 装配中心。
 *
 * <p>系统为不同生成模式提供独立 Agent，但 Agent 本身保持单例。
 * 会话隔离不靠“每个应用创建一个 Agent”，而是由调用方传入 threadId 和 metadata 完成，
 * 这样可以避免大量 per-app 对象缓存，同时仍保留每个应用的上下文记忆。</p>
 */
@Configuration
public class AgentConfig {

    /**
     * ReactAgent 的运行态检查点存储。
     *
     * <p>RedisSaver 用于保存 Agent 图执行过程中的会话状态；业务对话展示仍由
     * ChatHistory 表负责，两者服务于不同目的。</p>
     */
    @Bean
    public RedisSaver redisSaver(RedissonClient redissonClient) {
        return RedisSaver.builder()
                .redisson(redissonClient)
                .build();
    }

    @Bean
    public ReactAgent htmlAgent(ChatModel chatModel, RedisSaver redisSaver) {
        return buildAgent("html_agent", "生成单文件 HTML 应用", "prompt/codegen-html-system-prompt.txt",
                chatModel, redisSaver);
    }

    @Bean
    public ReactAgent multiFileAgent(ChatModel chatModel, RedisSaver redisSaver) {
        return buildAgent("multi_file_agent", "生成 HTML/CSS/JS 多文件应用", "prompt/codegen-multi-file-system-prompt.txt",
                chatModel, redisSaver);
    }

    @Bean
    public ReactAgent vueProjectAgent(ChatModel chatModel,
                                      RedisSaver redisSaver,
                                      FileWriteTool fileWriteTool,
                                      FileModifyTool fileModifyTool,
                                      FileReadTool fileReadTool,
                                      FileDeleteTool fileDeleteTool,
                                      FileDirReadTool fileDirReadTool) {
        return ReactAgent.builder()
                .name("vue_project_agent")
                .description("生成和修改 Vue 工程")
                .model(chatModel)
                .systemPrompt(readPrompt("prompt/codegen-vue-project-system-prompt.txt"))
                .saver(redisSaver)
                // Vue 工程模式依赖工具调用写入多个文件，工具名必须和提示词、前端展示协议保持一致。
                .methodTools(fileWriteTool, fileModifyTool, fileReadTool, fileDeleteTool, fileDirReadTool)
                .build();
    }

    /**
     * 代码生成类型路由 Agent。
     *
     * <p>路由 Agent 不挂载 RedisSaver，避免不同应用创建请求共享上下文导致判断漂移。</p>
     */
    @Bean
    public ReactAgent routingAgent(ChatModel chatModel) {
        return ReactAgent.builder()
                .name("routing_agent")
                .description("根据用户需求选择代码生成模式")
                .model(chatModel)
                .systemPrompt(readPrompt("prompt/codegen-routing-system-prompt.txt"))
                .build();
    }

    private ReactAgent buildAgent(String name, String description, String promptPath,
                                  ChatModel chatModel, RedisSaver redisSaver) {
        return ReactAgent.builder()
                .name(name)
                .description(description)
                .model(chatModel)
                .systemPrompt(readPrompt(promptPath))
                .saver(redisSaver)
                .build();
    }

    private String readPrompt(String path) {
        try (var inputStream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (inputStream == null) {
                throw new IllegalStateException("提示词资源不存在: " + path);
            }
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("读取提示词失败: " + path, e);
        }
    }
}
