package io.github.sceneryj.lingforgeai.config;

import com.alibaba.cloud.ai.graph.skills.SkillMetadata;
import com.alibaba.cloud.ai.graph.skills.registry.SkillRegistry;
import org.springframework.ai.chat.prompt.SystemPromptTemplate;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 技能白名单注册表。
 *
 * <p>FileSystemSkillRegistry 会加载目录下所有技能；后端 Agent 只需要暴露明确允许的技能，
 * 所以这里在官方注册表外包一层过滤，避免无关技能进入模型上下文。</p>
 */
public class AllowedSkillRegistry implements SkillRegistry {

    private final SkillRegistry delegate;
    private final Set<String> allowedSkillNames;

    public AllowedSkillRegistry(SkillRegistry delegate, Set<String> allowedSkillNames) {
        this.delegate = delegate;
        this.allowedSkillNames = Set.copyOf(allowedSkillNames);
    }

    @Override
    public Optional<SkillMetadata> get(String name) {
        if (!allowedSkillNames.contains(name)) {
            return Optional.empty();
        }
        return delegate.get(name);
    }

    @Override
    public List<SkillMetadata> listAll() {
        return delegate.listAll().stream()
                .filter(skill -> allowedSkillNames.contains(skill.getName()))
                .toList();
    }

    @Override
    public boolean contains(String name) {
        return allowedSkillNames.contains(name) && delegate.contains(name);
    }

    @Override
    public int size() {
        return listAll().size();
    }

    @Override
    public void reload() {
        delegate.reload();
    }

    @Override
    public String readSkillContent(String name) throws IOException {
        if (!contains(name)) {
            throw new IllegalStateException("Skill not allowed: " + name);
        }
        return delegate.readSkillContent(name);
    }

    @Override
    public String getSkillLoadInstructions() {
        return delegate.getSkillLoadInstructions();
    }

    @Override
    public String getRegistryType() {
        return delegate.getRegistryType();
    }

    @Override
    public SystemPromptTemplate getSystemPromptTemplate() {
        return delegate.getSystemPromptTemplate();
    }
}
