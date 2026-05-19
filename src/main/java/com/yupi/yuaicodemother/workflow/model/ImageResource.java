package com.yupi.yuaicodemother.workflow.model;

import java.io.Serializable;

/**
 * 工作流可注入到提示词中的素材资源。
 */
public record ImageResource(String category, String description, String url) implements Serializable {
}
