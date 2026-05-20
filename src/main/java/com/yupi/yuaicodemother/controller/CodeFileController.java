package com.yupi.yuaicodemother.controller;

import com.yupi.yuaicodemother.common.BaseResponse;
import com.yupi.yuaicodemother.common.ResultUtils;
import com.yupi.yuaicodemother.constant.UserConstant;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.exception.ThrowUtils;
import com.yupi.yuaicodemother.model.entity.App;
import com.yupi.yuaicodemother.model.entity.User;
import com.yupi.yuaicodemother.model.vo.CodeFileContentVO;
import com.yupi.yuaicodemother.model.vo.CodeFileNodeVO;
import com.yupi.yuaicodemother.service.AppService;
import com.yupi.yuaicodemother.service.CodeFileService;
import com.yupi.yuaicodemother.service.UserService;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 代码文件浏览接口。
 */
@RestController
@RequestMapping("/app/code")
public class CodeFileController {

    @Resource
    private CodeFileService codeFileService;

    @Resource
    private AppService appService;

    @Resource
    private UserService userService;

    @GetMapping("/tree/{appId}")
    public BaseResponse<List<CodeFileNodeVO>> listCodeTree(@PathVariable Long appId,
                                                           HttpServletRequest request) {
        validateCodeAccess(appId, request);
        return ResultUtils.success(codeFileService.listCodeFiles(appId));
    }

    @GetMapping("/content/{appId}")
    public BaseResponse<CodeFileContentVO> getCodeFileContent(@PathVariable Long appId,
                                                              @RequestParam String path,
                                                              HttpServletRequest request) {
        validateCodeAccess(appId, request);
        return ResultUtils.success(codeFileService.getCodeFileContent(appId, path));
    }

    /**
     * 代码文件接口会暴露完整源码，仅允许创建者或管理员访问。
     */
    private void validateCodeAccess(Long appId, HttpServletRequest request) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        App app = appService.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        User loginUser = userService.getLoginUser(request);
        boolean isAdmin = UserConstant.ADMIN_ROLE.equals(loginUser.getUserRole());
        if (!app.getUserId().equals(loginUser.getId()) && !isAdmin) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限查看该应用代码");
        }
    }
}
