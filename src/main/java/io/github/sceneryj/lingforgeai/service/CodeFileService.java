package io.github.sceneryj.lingforgeai.service;

import io.github.sceneryj.lingforgeai.model.vo.CodeFileContentVO;
import io.github.sceneryj.lingforgeai.model.vo.CodeFileNodeVO;

import java.util.List;

/**
 * 代码文件浏览服务。
 */
public interface CodeFileService {

    List<CodeFileNodeVO> listCodeFiles(Long appId);

    CodeFileContentVO getCodeFileContent(Long appId, String relativePath);
}
