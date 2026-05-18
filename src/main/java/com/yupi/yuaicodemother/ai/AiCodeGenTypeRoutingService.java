package com.yupi.yuaicodemother.ai;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.retry.NonTransientAiException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AI 代码生成类型智能路由服务。
 */
@Slf4j
@Service
public class AiCodeGenTypeRoutingService {

    private static final Pattern CODE_GEN_TYPE_PATTERN = Pattern.compile("(vue_project|multi_file|html)");

    @Resource
    @Qualifier("routingAgent")
    private ReactAgent routingAgent;

    /**
     * 根据用户需求智能选择代码生成类型。
     */
    public CodeGenTypeEnum routeCodeGenType(String userPrompt) {
        try {
            AssistantMessage response = routingAgent.call(userPrompt, RunnableConfig.builder()
                    .threadId("routing")
                    .build());
            CodeGenTypeEnum codeGenType = parseCodeGenType(response == null ? null : response.getText());
            if (codeGenType != null) {
                return codeGenType;
            }
            log.warn("AI 路由结果无法解析，原始输出: {}", response == null ? null : response.getText());
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 路由输出无法解析，无法判断代码生成类型");
        } catch (BusinessException e) {
            throw e;
        } catch (NonTransientAiException e) {
            log.warn("AI 路由模型调用失败: {}", e.getMessage());
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 路由模型调用失败：" + simplifyAiError(e.getMessage()));
        } catch (Exception e) {
            log.warn("AI 路由失败: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 路由失败：" + e.getMessage());
        }
    }

    CodeGenTypeEnum parseCodeGenType(String text) {
        if (text == null) {
            return null;
        }
        Matcher matcher = CODE_GEN_TYPE_PATTERN.matcher(text.toLowerCase());
        if (!matcher.find()) {
            return null;
        }
        return CodeGenTypeEnum.getEnumByValue(matcher.group(1));
    }

    private String simplifyAiError(String message) {
        if (message == null) {
            return "未知错误";
        }
        if (message.contains("401") || message.toLowerCase().contains("authentication")) {
            return "模型认证失败，请检查 AI_DEEPSEEK_API_KEY";
        }
        return message;
    }
}
