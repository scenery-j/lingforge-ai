/**
 * Vue 工程模式下暴露给 ReactAgent 的文件工具。
 *
 * <p>工具方法使用 Spring AI 的 {@code @Tool} 注解注册，保持稳定工具名供模型调用。
 * 文件路径统一限制在当前应用的 Vue 项目目录内，避免路径穿越和误删关键工程文件。</p>
 */
package com.yupi.yuaicodemother.ai.tools;
