package io.github.sceneryj.lingforgeai.ai;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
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
 *
 * <p>创建应用时只把用户原始需求交给 routingAgent，由模型在 html、multi_file、
 * vue_project 三种模式中选择。后端只解析模型输出，不再用关键词规则做兜底判断，
 * 以免复杂项目被硬编码逻辑误判为简单 HTML。</p>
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
        long startTime = System.currentTimeMillis();
        log.info("开始 AI 路由代码生成类型，promptLength={}", userPrompt == null ? 0 : userPrompt.length());
        try {
            AssistantMessage response = routingAgent.call(userPrompt, RunnableConfig.builder()
                    .threadId("routing")
                    .build());
            String responseText = response == null ? null : response.getText();
            CodeGenTypeEnum codeGenType = parseCodeGenType(responseText);
            if (codeGenType != null) {
                log.info("AI 路由完成，codeGenType={}, cost={}ms", codeGenType.getValue(), System.currentTimeMillis() - startTime);
                return codeGenType;
            }
            String aiError = tryParseAiError(responseText);
            if (aiError != null) {
                log.warn("AI 路由模型返回错误文本，cost={}ms, error={}", System.currentTimeMillis() - startTime, aiError);
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 路由模型调用失败：" + aiError);
            }
            // 解析失败时直接暴露错误，让调用方和用户知道路由模型输出异常，而不是悄悄降级。
            log.warn("AI 路由结果无法解析，outputLength={}, cost={}ms",
                    responseText == null ? 0 : responseText.length(),
                    System.currentTimeMillis() - startTime);
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 路由输出无法解析，无法判断代码生成类型");
        } catch (BusinessException e) {
            throw e;
        } catch (NonTransientAiException e) {
            log.warn("AI 路由模型调用失败，cost={}ms, error={}", System.currentTimeMillis() - startTime, e.getMessage());
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "AI 路由模型调用失败：" + simplifyAiError(e.getMessage()));
        } catch (Exception e) {
            log.warn("AI 路由失败，cost={}ms, error={}", System.currentTimeMillis() - startTime, e.getMessage(), e);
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

    private String tryParseAiError(String text) {
        if (text == null) {
            return null;
        }
        String lowerText = text.toLowerCase();
        if (text.contains("401")
                || lowerText.contains("authentication")
                || lowerText.contains("api key")
                || lowerText.contains("invalid_request_error")) {
            return "模型认证失败，请检查 AI_DEEPSEEK_API_KEY 或 DEEPSEEK_API_KEY";
        }
        return null;
    }

    private String simplifyAiError(String message) {
        if (message == null) {
            return "未知错误";
        }
        if (message.contains("401") || message.toLowerCase().contains("authentication")) {
            return "模型认证失败，请检查 AI_DEEPSEEK_API_KEY 或 DEEPSEEK_API_KEY";
        }
        return message;
    }
}
