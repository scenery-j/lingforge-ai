package io.github.sceneryj.lingforgeai.controller;

import io.github.sceneryj.lingforgeai.common.BaseResponse;
import io.github.sceneryj.lingforgeai.common.ResultUtils;
import io.github.sceneryj.lingforgeai.constant.UserConstant;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.exception.ThrowUtils;
import io.github.sceneryj.lingforgeai.model.entity.App;
import io.github.sceneryj.lingforgeai.model.entity.User;
import io.github.sceneryj.lingforgeai.model.vo.CodeFileContentVO;
import io.github.sceneryj.lingforgeai.model.vo.CodeFileNodeVO;
import io.github.sceneryj.lingforgeai.service.AppService;
import io.github.sceneryj.lingforgeai.service.CodeFileService;
import io.github.sceneryj.lingforgeai.service.UserService;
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
