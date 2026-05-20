package com.yupi.yuaicodemother.service;

import com.yupi.yuaicodemother.model.vo.CodeFileContentVO;
import com.yupi.yuaicodemother.model.vo.CodeFileNodeVO;

import java.util.List;

/**
 * 代码文件浏览服务。
 */
public interface CodeFileService {

    List<CodeFileNodeVO> listCodeFiles(Long appId);

    CodeFileContentVO getCodeFileContent(Long appId, String relativePath);
}
