package io.github.sceneryj.lingforgeai.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 代码文件树节点。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CodeFileNodeVO implements Serializable {

    private String name;

    private String path;

    private boolean directory;

    private boolean previewable;

    private String language;

    private Long size;

    private List<CodeFileNodeVO> children;
}
