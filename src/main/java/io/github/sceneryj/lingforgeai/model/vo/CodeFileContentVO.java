package io.github.sceneryj.lingforgeai.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 代码文件内容。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CodeFileContentVO implements Serializable {

    private String path;

    private String name;

    private String language;

    private String content;

    private boolean previewable;
}
