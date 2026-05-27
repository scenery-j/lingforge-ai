package io.github.sceneryj.lingforgeai.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.core.util.StrUtil;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;
import io.github.sceneryj.lingforgeai.ai.AiCodeGenTypeRoutingService;
import io.github.sceneryj.lingforgeai.constant.AppConstant;
import io.github.sceneryj.lingforgeai.core.AiCodeGeneratorFacade;
import io.github.sceneryj.lingforgeai.core.builder.VueProjectBuilder;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.exception.ThrowUtils;
import io.github.sceneryj.lingforgeai.model.dto.app.AppAddRequest;
import io.github.sceneryj.lingforgeai.model.dto.app.AppQueryRequest;
import io.github.sceneryj.lingforgeai.model.entity.App;
import io.github.sceneryj.lingforgeai.mapper.AppMapper;
import io.github.sceneryj.lingforgeai.model.entity.User;
import io.github.sceneryj.lingforgeai.model.enums.ChatHistoryMessageTypeEnum;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.model.vo.AppGenerationStatusVO;
import io.github.sceneryj.lingforgeai.model.vo.AppVO;
import io.github.sceneryj.lingforgeai.model.vo.UserVO;
import io.github.sceneryj.lingforgeai.service.AppGenerationSessionService;
import io.github.sceneryj.lingforgeai.service.AppService;
import io.github.sceneryj.lingforgeai.service.AppFileCleanupService;
import io.github.sceneryj.lingforgeai.service.ChatHistoryService;
import io.github.sceneryj.lingforgeai.service.ScreenshotService;
import io.github.sceneryj.lingforgeai.service.UserService;
import com.alibaba.cloud.ai.graph.store.StoreItem;
import io.github.sceneryj.lingforgeai.workflow.ClientWorkflowEventMapper;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowRunner;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.io.File;
import java.io.Serializable;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 应用业务服务实现。
 *
 * <p>这里是应用生命周期的主编排点：创建应用时调用 AI 路由确定生成模式，
 * 对话生成时调用 AI 代码生成门面，部署时处理 Vue 构建和静态资源复制。
 * Controller 只保留接口层职责，核心业务判断集中在该服务中。</p>
 *
 * @author LingForge AI Contributors
 */
@Service
@Slf4j
public class AppServiceImpl extends ServiceImpl<AppMapper, App> implements AppService {

    @Resource
    private UserService userService;

    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;

    @Resource
    private CodeGenWorkflowRunner codeGenWorkflowRunner;

    @Resource
    private ClientWorkflowEventMapper clientWorkflowEventMapper;

    @Resource
    private ChatHistoryService chatHistoryService;

    @Resource
    private AppGenerationSessionService appGenerationSessionService;

    @Resource
    private VueProjectBuilder vueProjectBuilder;

    @Resource
    private ScreenshotService screenshotService;

    @Resource
    private AiCodeGenTypeRoutingService aiCodeGenTypeRoutingService;

    @Resource
    private AppFileCleanupService appFileCleanupService;

    @Resource
    private com.alibaba.cloud.ai.graph.store.stores.MemoryStore appLongTermMemoryStore;

    @Resource
    private org.redisson.api.RedissonClient redissonClient;

    @Override
    public Flux<WorkflowStreamEvent> chatToGenCode(Long appId, String message, User loginUser) {
        return chat(appId, message, loginUser);
    }

    @Override
    public Flux<WorkflowStreamEvent> chat(Long appId, String message, User loginUser) {
        // 1. 参数校验
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        ThrowUtils.throwIf(StrUtil.isBlank(message), ErrorCode.PARAMS_ERROR, "消息不能为空");
        // 2. 查询应用信息
        App app = this.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        // 3. 权限校验
        if (!app.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限访问该应用");
        }
        // 4. 获取代码生成类型
        CodeGenTypeEnum codeGenTypeEnum = CodeGenTypeEnum.getEnumByValue(app.getCodeGenType());
        if (codeGenTypeEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "应用代码生成类型错误");
        }
        Flux<WorkflowStreamEvent> workflowFlux = createGenerationWorkflow(app, message, loginUser, codeGenTypeEnum);
        // chat 请求先进入 app 级生成会话注册表。若同一 app 已在生成中，
        // 这里返回已有会话的 replay 流，避免重复启动 Graph 工作流和重复写文件。
        return appGenerationSessionService.subscribeOrStart(appId, message, codeGenTypeEnum, workflowFlux)
                .filter(event -> event != null
                        && (StrUtil.isNotBlank(event.displayText()) || event.payload() != null));
    }

    private Flux<WorkflowStreamEvent> createGenerationWorkflow(App app,
                                                               String message,
                                                               User loginUser,
                                                               CodeGenTypeEnum codeGenTypeEnum) {
        Long appId = app.getId();
        return Flux.defer(() -> {
            // 只有真实 source 被启动时才写入用户消息和最终 summary。
            // 复用运行中会话的订阅者不会进入这个 defer，因此不会重复持久化历史。
            chatHistoryService.addChatMessage(appId, message, ChatHistoryMessageTypeEnum.USER.getValue(), loginUser.getId());
            GenerationHistoryMarkdownBuilder historyBuilder = new GenerationHistoryMarkdownBuilder(app.getAppName(), message);
            boolean compactClientOutput = shouldUseCompactClientOutput(appId, message, codeGenTypeEnum);
            return codeGenWorkflowRunner.run(appId, message, codeGenTypeEnum, appLongTermMemoryStore)
                .<WorkflowStreamEvent>handle((event, sink) -> {
                    WorkflowStreamEvent clientEvent = clientWorkflowEventMapper.toClientEvent(event, compactClientOutput);
                    if (clientEvent != null) {
                        historyBuilder.append(clientEvent);
                        sink.next(clientEvent);
                    }
                })
                .doOnComplete(() -> chatHistoryService.addChatEvent(
                        appId, ChatHistoryMessageTypeEnum.AI.getValue(),
                        "generation_summary",
                        historyBuilder.buildSuccessMessage(),
                        historyBuilder.buildSuccessMessage(),
                        null, loginUser.getId()))
                .doOnError(error -> chatHistoryService.addChatEvent(
                        appId, ChatHistoryMessageTypeEnum.AI.getValue(),
                        "app_error",
                        historyBuilder.buildFailureMessage(error.getMessage()),
                        historyBuilder.buildFailureMessage(error.getMessage()),
                        null, loginUser.getId()))
                    .filter(event -> event != null
                            && (StrUtil.isNotBlank(event.displayText()) || event.payload() != null));
        });
    }

    @Override
    public AppGenerationStatusVO getGenerationStatus(Long appId, User loginUser) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        App app = this.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        if (!app.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限访问该应用");
        }
        boolean generating = appGenerationSessionService.isRunning(appId);
        boolean generated = hasGeneratedFiles(app);
        boolean historyReady = hasGenerationSummary(appId);
        String status = generating ? "running" : (generated || historyReady ? "generated" : "not_started");
        return AppGenerationStatusVO.builder()
                .generating(generating)
                .generated(generated)
                .historyReady(historyReady)
                .status(status)
                .build();
    }

    private boolean hasGeneratedFiles(App app) {
        if (app == null || app.getId() == null || StrUtil.isBlank(app.getCodeGenType())) {
            return false;
        }
        Path root = Path.of(AppConstant.CODE_OUTPUT_ROOT_DIR, app.getCodeGenType() + "_" + app.getId());
        File[] files = root.toFile().listFiles(file -> !file.isHidden()
                && !"node_modules".equals(file.getName())
                && !"dist".equals(file.getName()));
        return files != null && files.length > 0;
    }

    private boolean hasGenerationSummary(Long appId) {
        return chatHistoryService.count(QueryWrapper.create()
                .eq("appId", appId)
                .eq("messageType", ChatHistoryMessageTypeEnum.AI.getValue())
                .eq("eventType", "generation_summary")) > 0;
    }

    private boolean shouldUseCompactClientOutput(Long appId, String message, CodeGenTypeEnum codeGenTypeEnum) {
        if (codeGenTypeEnum != CodeGenTypeEnum.VUE_PROJECT) {
            return false;
        }
        if (StrUtil.contains(message, "选中元素信息")) {
            return true;
        }
        long historyCount = chatHistoryService.count(QueryWrapper.create()
                .eq("appId", appId)
                .eq("messageType", ChatHistoryMessageTypeEnum.AI.getValue()));
        return historyCount > 0;
    }

    static final class GenerationHistoryMarkdownBuilder {

        private static final String NODE_GENERAL_CHAT = "general_chat";

        private final StringBuilder markdown = new StringBuilder();
        private final Map<Integer, StepRecord> steps = new java.util.LinkedHashMap<>();
        private final List<FileChangeRecord> fileChanges = new ArrayList<>();
        private final String userMessage;
        private final StringBuilder assistantText = new StringBuilder();
        private boolean hasError;
        private boolean hasGenerationActivity;

        private GenerationHistoryMarkdownBuilder(String appName, String userMessage) {
            this.userMessage = userMessage;
            markdown.append("## 生成过程记录\n\n");
            markdown.append("应用名称：")
                    .append(StrUtil.blankToDefault(appName, "未命名应用"))
                    .append("\n\n");
        }

        private void append(WorkflowStreamEvent event) {
            if (event == null) {
                return;
            }
            if ("app_error".equals(event.eventType())) {
                hasError = true;
            }
            String eventType = StrUtil.blankToDefault(event.eventType(), "");
            if (ClientWorkflowEventMapper.MESSAGE_DELTA.equals(eventType)) {
                if (NODE_GENERAL_CHAT.equals(event.node())) {
                    assistantText.append(StrUtil.nullToDefault(event.displayText(), ""));
                }
                return;
            }
            if (ClientWorkflowEventMapper.STEP_DETAIL.equals(eventType)) {
                String detailContent = StrUtil.nullToDefault(event.displayText(), "");
                if (detailContent.isEmpty()) {
                    return;
                }
                appendStepDetail(event, detailContent);
                return;
            }
            String content = StrUtil.trim(event.displayText());
            if (StrUtil.isBlank(content)) {
                return;
            }
            switch (eventType) {
                case ClientWorkflowEventMapper.STEP -> {
                    hasGenerationActivity = true;
                    appendStep(event, content);
                }
                case ClientWorkflowEventMapper.FILE_CHANGED -> {
                    hasGenerationActivity = true;
                    appendFileChange(event, content);
                }
                case ClientWorkflowEventMapper.ERROR -> {
                    hasError = true;
                    markdown.append("## 生成失败\n\n").append(content).append("\n\n");
                }
                default -> {
                    if (!"done".equals(event.eventType())) {
                        markdown.append(content).append("\n\n");
                    }
                }
            }
        }

        private String buildSuccessMessage() {
            if (hasError) {
                return buildFailureMessage("工作流执行过程中出现错误，已停止后续步骤。");
            }
            String assistantReply = assistantText.toString();
            if (!hasGenerationActivity && StrUtil.isNotBlank(assistantReply)) {
                return assistantReply.strip();
            }
            StringBuilder builder = new StringBuilder();
            if (StrUtil.isNotBlank(assistantReply)) {
                builder.append(assistantReply.strip()).append("\n\n");
            }
            builder.append("## 本轮需求\n\n")
                    .append(userMessage)
                    .append("\n\n")
                    .append(buildProcessMarkdown())
                    .append("## 生成完成\n\n本次生成流程已结束。");
            return builder.toString();
        }

        private String buildFailureMessage(String errorMessage) {
            StringBuilder builder = new StringBuilder();
            String assistantReply = assistantText.toString();
            if (StrUtil.isNotBlank(assistantReply)) {
                builder.append(assistantReply.strip()).append("\n\n");
            }
            builder.append("## 本轮需求\n\n")
                    .append(userMessage)
                    .append("\n\n")
                    .append(buildProcessMarkdown())
                    .append("## 生成失败\n\n")
                    .append(StrUtil.blankToDefault(errorMessage, "生成过程中出现未知错误。"));
            return builder.toString();
        }

        private void appendStep(WorkflowStreamEvent event, String fallbackTitle) {
            Object titleValue = event.payload() == null ? null : event.payload().get("title");
            String title = StrUtil.blankToDefault(titleValue == null ? null : String.valueOf(titleValue), fallbackTitle);
            if (event.stepNo() == null) {
                markdown.append("### ").append(title).append("\n\n");
                return;
            }
            steps.computeIfAbsent(event.stepNo(), stepNo -> new StepRecord(stepNo, title))
                    .title = title;
        }

        private void appendStepDetail(WorkflowStreamEvent event, String content) {
            if (event.stepNo() == null) {
                markdown.append(content).append("\n\n");
                return;
            }
            StepRecord step = steps.computeIfAbsent(event.stepNo(), stepNo -> new StepRecord(stepNo, ""));
            step.detail.append(content);
        }

        private void appendFileChange(WorkflowStreamEvent event, String fallbackPath) {
            String action = event.payload() == null ? "" : String.valueOf(event.payload().getOrDefault("action", ""));
            String path = event.payload() == null ? fallbackPath : String.valueOf(event.payload().getOrDefault("path", fallbackPath));
            if (StrUtil.isBlank(path)) {
                return;
            }
            fileChanges.add(new FileChangeRecord(action, path));
        }

        private String formatFileAction(String action) {
            return switch (StrUtil.blankToDefault(action, "")) {
                case "create" -> "新建";
                case "modify" -> "修改";
                case "delete" -> "删除";
                default -> "写入";
            };
        }

        private String buildProcessMarkdown() {
            StringBuilder builder = new StringBuilder(markdown);
            steps.values().forEach(step -> {
                builder.append("### STEP ")
                        .append(step.stepNo)
                        .append(": ")
                        .append(StrUtil.blankToDefault(step.title, "处理项目任务"))
                        .append("\n\n");
                String detail = normalizeMarkdownDetail(step.detail.toString());
                if (StrUtil.isNotBlank(detail)) {
                    builder.append(detail).append("\n\n");
                }
            });
            fileChanges.forEach(fileChange -> builder.append("- ")
                    .append(formatFileAction(fileChange.action))
                    .append(" `")
                    .append(fileChange.path)
                    .append("`\n\n"));
            return builder.toString();
        }

        private String normalizeMarkdownDetail(String content) {
            if (StrUtil.isBlank(content)) {
                return "";
            }
            StringBuilder result = new StringBuilder();
            StringBuilder paragraph = new StringBuilder();
            boolean inFence = false;
            for (String rawLine : preprocessMarkdownDetail(content).split("\\R")) {
                String line = rawLine.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.startsWith("```")) {
                    flushHistoryParagraph(result, paragraph);
                    inFence = !inFence;
                    result.append(line).append('\n');
                    continue;
                }
                if (inFence) {
                    result.append(rawLine).append('\n');
                    continue;
                }
                line = normalizeMarkdownHeading(line);
                if (line.matches("^#{1,6}\\s+.*")) {
                    flushHistoryParagraph(result, paragraph);
                    result.append(line).append("\n\n");
                    continue;
                }
                if (isHistoryMarkdownBlockLine(line)) {
                    flushHistoryParagraph(result, paragraph);
                    result.append(normalizeMarkdownBlockLine(line)).append("\n\n");
                    continue;
                }
                paragraph.append(line);
            }
            flushHistoryParagraph(result, paragraph);
            return result.toString().replaceAll("\\n{3,}", "\n\n").trim();
        }

        private String preprocessMarkdownDetail(String content) {
            return content
                    .replace("\r\n", "\n")
                    .replace('\r', '\n')
                    .replaceAll("(#{1,6})(?!#)\\s*(" + knownHistoryHeadingAlternatives() + ")", "\n$1 $2\n")
                    .replaceAll("([。！？；;：:])\\s*([-*+])\\s*(?=\\S)", "$1\n$2 ")
                    .replaceAll("(?m)^\\s*([-*+])\\s*(?=\\S)", "$1 ")
                    .replaceAll("(?m)^\\s*(\\d+\\.)\\s*(?=\\S)", "$1 ")
                    .replaceAll("(?m)^\\s*\\|\\s*", "| ");
        }

        private String knownHistoryHeadingAlternatives() {
            return "需求理解|功能点拆解|影响范围|注意事项|技术方案|整体思路|组件树|路由设计|数据流|文件清单|实现步骤|构建结果|检查结果";
        }

        private void flushHistoryParagraph(StringBuilder result, StringBuilder paragraph) {
            if (paragraph.isEmpty()) {
                return;
            }
            result.append(paragraph.toString().replaceAll("\\s+", " ").trim()).append("\n\n");
            paragraph.setLength(0);
        }

        private String normalizeMarkdownHeading(String line) {
            if (line.matches("^#{1,6}\\s+.*")) {
                return line;
            }
            java.util.regex.Matcher splitHeadingMatcher = java.util.regex.Pattern
                    .compile("^(#(?:\\s+#){1,5})\\s*(.*)$")
                    .matcher(line);
            if (splitHeadingMatcher.matches()) {
                return splitHeadingMatcher.group(1).replace(" ", "") + " " + splitHeadingMatcher.group(2);
            }
            return line.replaceAll("^(#{1,6})(\\S)", "$1 $2");
        }

        private String normalizeMarkdownBlockLine(String line) {
            return line
                    .replaceAll("^([-*+])\\s*(\\S)", "$1 $2")
                    .replaceAll("^(\\d+\\.)\\s*(\\S)", "$1 $2");
        }

        private boolean isHistoryMarkdownBlockLine(String line) {
            return line.matches("^([-*+]\\s+|\\d+\\.\\s+|>\\s+|\\|.*\\|).*")
                    || line.matches("^(-{3,}|\\*{3,}|_{3,})$");
        }

        private static final class StepRecord {
            private final int stepNo;
            private String title;
            private final StringBuilder detail = new StringBuilder();

            private StepRecord(int stepNo, String title) {
                this.stepNo = stepNo;
                this.title = title;
            }
        }

        private record FileChangeRecord(String action, String path) {
        }
    }

    @Override
    public Long createApp(AppAddRequest appAddRequest, User loginUser) {
        // 参数校验
        String initPrompt = appAddRequest.getInitPrompt();
        ThrowUtils.throwIf(StrUtil.isBlank(initPrompt), ErrorCode.PARAMS_ERROR, "初始化 prompt 不能为空");
        // 构造入库对象
        App app = new App();
        BeanUtil.copyProperties(appAddRequest, app);
        app.setUserId(loginUser.getId());
        // 应用名称暂时为 initPrompt 前 12 位
        app.setAppName(initPrompt.substring(0, Math.min(initPrompt.length(), 12)));
        // 生成类型完全由 AI 路由 Agent 判断，避免后端用关键词规则替用户需求做二次猜测。
        CodeGenTypeEnum selectedCodeGenType = aiCodeGenTypeRoutingService.routeCodeGenType(initPrompt);
        app.setCodeGenType(selectedCodeGenType.getValue());
        // 插入数据库
        boolean result = this.save(app);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        log.info("应用创建成功，ID: {}, 类型: {}", app.getId(), selectedCodeGenType.getValue());
        return app.getId();
    }

    @Override
    public String deployApp(Long appId, User loginUser) {
        // 1. 参数校验
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        ThrowUtils.throwIf(loginUser == null, ErrorCode.NOT_LOGIN_ERROR, "用户未登录");
        // 2. 查询应用信息
        App app = this.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        // 3. 权限校验，仅本人可以部署自己的应用
        if (!app.getUserId().equals(loginUser.getId())) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限部署该应用");
        }
        // 4. 检查是否已有 deployKey
        String deployKey = app.getDeployKey();
        // 如果没有，则生成 6 位 deployKey（字母 + 数字）
        if (StrUtil.isBlank(deployKey)) {
            deployKey = RandomUtil.randomString(6);
        }
        // 5. 获取代码生成类型，获取原始代码生成路径（应用访问目录）
        String codeGenType = app.getCodeGenType();
        String sourceDirName = codeGenType + "_" + appId;
        String sourceDirPath = AppConstant.CODE_OUTPUT_ROOT_DIR + File.separator + sourceDirName;
        // 6. 检查路径是否存在
        File sourceDir = new File(sourceDirPath);
        if (!sourceDir.exists() || !sourceDir.isDirectory()) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "应用代码路径不存在，请先生成应用");
        }
        // 7. Vue 项目特殊处理：执行构建
        CodeGenTypeEnum codeGenTypeEnum = CodeGenTypeEnum.getEnumByValue(codeGenType);
        if (codeGenTypeEnum == CodeGenTypeEnum.VUE_PROJECT) {
            // 部署只需要 dist，优先复用生成阶段已经构建好的产物，源码更新后才重新构建。
            VueProjectBuilder.BuildResult buildResult = vueProjectBuilder.buildProjectWithResult(sourceDirPath, true);
            ThrowUtils.throwIf(!buildResult.success(), ErrorCode.SYSTEM_ERROR, "Vue 项目构建失败：" + buildResult.message());
            // 检查 dist 目录是否存在
            File distDir = new File(sourceDirPath, "dist");
            ThrowUtils.throwIf(!distDir.exists(), ErrorCode.SYSTEM_ERROR, "Vue 项目构建完成但未生成 dist 目录");
            // 构建完成后，需要将构建后的文件复制到部署目录
            sourceDir = distDir;
        }
        // 部署目录使用 deployKey 隔离，避免暴露内部 appId，同时支持同一应用重复部署覆盖。
        String deployDirPath = AppConstant.CODE_DEPLOY_ROOT_DIR + File.separator + deployKey;
        try {
            FileUtil.copyContent(sourceDir, new File(deployDirPath), true);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "应用部署失败：" + e.getMessage());
        }
        // 9. 更新数据库
        App updateApp = new App();
        updateApp.setId(appId);
        updateApp.setDeployKey(deployKey);
        updateApp.setDeployedTime(LocalDateTime.now());
        boolean updateResult = this.updateById(updateApp);
        ThrowUtils.throwIf(!updateResult, ErrorCode.OPERATION_ERROR, "更新应用部署信息失败");
        // 10. 得到可访问的 URL 地址
        String appDeployUrl = String.format("%s/%s", AppConstant.CODE_DEPLOY_HOST, deployKey);
        // 11. 异步生成截图并且更新应用封面
        generateAppScreenshotAsync(appId, appDeployUrl);
        return appDeployUrl;
    }

    /**
     * 异步生成应用截图并更新封面
     *
     * @param appId  应用ID
     * @param appUrl 应用访问URL
     */
    @Override
    public void generateAppScreenshotAsync(Long appId, String appUrl) {
        // 使用虚拟线程并执行
        Thread.startVirtualThread(() -> {
            // 调用截图服务生成截图并上传
            String screenshotUrl = screenshotService.generateAndUploadScreenshot(appUrl);
            // 更新数据库的封面
            App updateApp = new App();
            updateApp.setId(appId);
            updateApp.setCover(screenshotUrl);
            boolean updated = this.updateById(updateApp);
            ThrowUtils.throwIf(!updated, ErrorCode.OPERATION_ERROR, "更新应用封面字段失败");
        });
    }

    @Override
    public AppVO getAppVO(App app) {
        if (app == null) {
            return null;
        }
        AppVO appVO = new AppVO();
        BeanUtil.copyProperties(app, appVO);
        // 关联查询用户信息
        Long userId = app.getUserId();
        if (userId != null) {
            User user = userService.getById(userId);
            UserVO userVO = userService.getUserVO(user);
            appVO.setUser(userVO);
        }
        return appVO;
    }

    @Override
    public List<AppVO> getAppVOList(List<App> appList) {
        if (CollUtil.isEmpty(appList)) {
            return new ArrayList<>();
        }
        // 批量获取用户信息，避免 N+1 查询问题
        Set<Long> userIds = appList.stream()
                .map(App::getUserId)
                .collect(Collectors.toSet());
        Map<Long, UserVO> userVOMap = userService.listByIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, userService::getUserVO));
        return appList.stream().map(app -> {
            AppVO appVO = getAppVO(app);
            UserVO userVO = userVOMap.get(app.getUserId());
            appVO.setUser(userVO);
            return appVO;
        }).collect(Collectors.toList());
    }

    @Override
    public QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest) {
        if (appQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数为空");
        }
        Long id = appQueryRequest.getId();
        String appName = appQueryRequest.getAppName();
        String cover = appQueryRequest.getCover();
        String initPrompt = appQueryRequest.getInitPrompt();
        String codeGenType = appQueryRequest.getCodeGenType();
        String deployKey = appQueryRequest.getDeployKey();
        Integer priority = appQueryRequest.getPriority();
        Long userId = appQueryRequest.getUserId();
        String sortField = appQueryRequest.getSortField();
        String sortOrder = appQueryRequest.getSortOrder();
        return QueryWrapper.create()
                .eq("id", id)
                .like("appName", appName)
                .like("cover", cover)
                .like("initPrompt", initPrompt)
                .eq("codeGenType", codeGenType)
                .eq("deployKey", deployKey)
                .eq("priority", priority)
                .eq("userId", userId)
                .orderBy(sortField, "ascend".equals(sortOrder));
    }

    /**
     * 删除应用时，关联删除对话历史
     *
     * @param id
     * @return
     */
    @Override
    public boolean removeById(Serializable id) {
        if (id == null) {
            return false;
        }
        long appId = Long.parseLong(id.toString());
        if (appId <= 0) {
            return false;
        }
        App app = this.getById(appId);
        if (app == null) {
            return false;
        }
        // 先删除关联的对话历史
        try {
            chatHistoryService.deleteByAppId(appId);
        } catch (Exception e) {
            log.error("删除应用关联的对话历史失败，appId={}, error={}", appId, e.getMessage(), e);
        }
        // 清理长期记忆 Store
        cleanupAppLongTermMemory(appId);
        // 清理 Redis 短期记忆 checkpoint
        cleanupAppCheckpoints(appId);
        // 删除应用
        boolean removed = super.removeById(id);
        if (removed) {
            appFileCleanupService.cleanupAppFiles(app);
        }
        return removed;
    }

    private void cleanupAppLongTermMemory(long appId) {
        try {
            List<String> ns = List.of("app", String.valueOf(appId));
            for (String key : List.of("user_prefs", "project_summary", "design_decisions", "known_issues")) {
                appLongTermMemoryStore.getItem(ns, key).ifPresent(item -> {
                    // MemoryStore 没有 deleteItem，用空值覆盖
                    appLongTermMemoryStore.putItem(
                            StoreItem.of(ns, key, java.util.Map.of()));
                });
            }
            log.info("已清理应用长期记忆 Store，appId={}", appId);
        } catch (Exception e) {
            log.warn("清理长期记忆失败，appId={}, error={}", appId, e.getMessage());
        }
    }

    private void cleanupAppCheckpoints(long appId) {
        try {
            String keyPattern = "*app:chat:" + appId + "*";
            var keys = redissonClient.getKeys();
            for (String key : keys.getKeysStreamByPattern(keyPattern, 10).toList()) {
                keys.delete(key);
            }
            log.info("已清理应用 Redis checkpoint，appId={}, pattern={}", appId, keyPattern);
        } catch (Exception e) {
            log.warn("清理 Redis checkpoint 失败，appId={}, error={}", appId, e.getMessage());
        }
    }
}
