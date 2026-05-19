package com.yupi.yuaicodemother.config;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.skills.SkillsAgentHook;
import com.alibaba.cloud.ai.graph.checkpoint.savers.redis.RedisSaver;
import com.alibaba.cloud.ai.graph.skills.registry.SkillRegistry;
import com.alibaba.cloud.ai.graph.skills.registry.filesystem.FileSystemSkillRegistry;
import com.yupi.yuaicodemother.ai.tools.VueProjectTool;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.CollectionUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * Spring AI Alibaba ReactAgent 装配中心。
 *
 * <p>系统为不同生成模式提供独立 Agent，但 Agent 本身保持单例。
 * 会话隔离不靠“每个应用创建一个 Agent”，而是由调用方传入 threadId 和 metadata 完成，
 * 这样可以避免大量 per-app 对象缓存，同时仍保留每个应用的上下文记忆。</p>
 */
@Slf4j
@Configuration
public class AgentConfig {

    private static final Set<String> VUE_PROJECT_SKILL_NAMES = Set.of(
            "ui-ux-pro-max",
            "frontend-design"
    );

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
                                      List<VueProjectTool> vueProjectTools,
                                      SkillsAgentHook vueProjectSkillsHook) {
        if (CollectionUtils.isEmpty(vueProjectTools)) {
            throw new IllegalStateException("vueProjectAgent 至少需要注册一个 VueProjectTool");
        }
        log.info("注册 Vue 工程 Agent 工具，count={}, tools={}",
                vueProjectTools.size(),
                vueProjectTools.stream().map(tool -> tool.getClass().getSimpleName()).toList());
        return ReactAgent.builder()
                .name("vue_project_agent")
                .description("生成和修改 Vue 工程")
                .model(chatModel)
                .systemPrompt(readPrompt("prompt/codegen-vue-project-system-prompt.txt"))
                .saver(redisSaver)
                .methodTools(vueProjectTools.toArray())
                .hooks(List.of(vueProjectSkillsHook))
                .returnReasoningContents(false)
                .build();
    }

    @Bean
    public SkillRegistry vueProjectSkillRegistry() {
        String userSkillsDirectory = System.getProperty("user.home") + "/.agents/skills";
        SkillRegistry fileSystemSkillRegistry = FileSystemSkillRegistry.builder()
                .userSkillsDirectory(userSkillsDirectory)
                .build();
        SkillRegistry allowedSkillRegistry = new AllowedSkillRegistry(fileSystemSkillRegistry, VUE_PROJECT_SKILL_NAMES);
        log.info("注册 Vue 工程 Agent Skills，count={}, skills={}",
                allowedSkillRegistry.size(),
                allowedSkillRegistry.listAll().stream().map(skill -> skill.getName()).toList());
        return allowedSkillRegistry;
    }

    @Bean
    public SkillsAgentHook vueProjectSkillsHook(SkillRegistry vueProjectSkillRegistry) {
        return SkillsAgentHook.builder()
                .skillRegistry(vueProjectSkillRegistry)
                .autoReload(true)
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

    @Bean
    public ReactAgent imagePlanAgent(ChatModel chatModel) {
        return ReactAgent.builder()
                .name("image_plan_agent")
                .description("为代码生成工作流规划可选素材收集任务")
                .model(chatModel)
                .systemPrompt(readPrompt("prompt/workflow-image-plan-system-prompt.txt"))
                .returnReasoningContents(false)
                .build();
    }

    @Bean
    public ReactAgent qualityCheckAgent(ChatModel chatModel) {
        return ReactAgent.builder()
                .name("quality_check_agent")
                .description("检查生成项目的代码质量")
                .model(chatModel)
                .systemPrompt(readPrompt("prompt/workflow-code-quality-system-prompt.txt"))
                .returnReasoningContents(false)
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
