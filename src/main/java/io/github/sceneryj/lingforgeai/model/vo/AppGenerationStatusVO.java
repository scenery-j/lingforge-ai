package io.github.sceneryj.lingforgeai.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 应用生成状态。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppGenerationStatusVO implements Serializable {

    /**
     * 是否正在生成中。
     */
    private boolean generating;

    /**
     * 是否已有生成产物。
     */
    private boolean generated;

    /**
     * 最近一次生成是否已完成并写入历史。
     */
    private boolean historyReady;

    /**
     * 前端展示状态：running / generated / not_started。
     */
    private String status;

    private static final long serialVersionUID = 1L;
}
