package com.yupi.yuaicodemother.workflow.service;

import com.yupi.yuaicodemother.workflow.model.ImageCollectionPlan;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 素材收集扩展点。
 *
 * <p>第一版先返回空结果，保证工作流结构稳定；后续可在这里接入图片搜索、
 * 插画、架构图和 Logo 生成服务。</p>
 */
@Slf4j
@Service
public class ImageResourceCollector {

    public List<ImageResource> collectContentImages(List<ImageCollectionPlan.ImageSearchTask> tasks) {
        log.info("内容图片收集暂未接入外部服务，tasks={}", tasks == null ? 0 : tasks.size());
        return List.of();
    }

    public List<ImageResource> collectIllustrations(List<ImageCollectionPlan.IllustrationTask> tasks) {
        log.info("插画收集暂未接入外部服务，tasks={}", tasks == null ? 0 : tasks.size());
        return List.of();
    }

    public List<ImageResource> collectDiagrams(List<ImageCollectionPlan.DiagramTask> tasks) {
        log.info("架构图生成暂未接入外部服务，tasks={}", tasks == null ? 0 : tasks.size());
        return List.of();
    }

    public List<ImageResource> collectLogos(List<ImageCollectionPlan.LogoTask> tasks) {
        log.info("Logo 生成暂未接入外部服务，tasks={}", tasks == null ? 0 : tasks.size());
        return List.of();
    }
}
