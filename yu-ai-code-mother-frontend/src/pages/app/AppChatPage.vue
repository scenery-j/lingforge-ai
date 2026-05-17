<template>
  <div id="appChatPage">
    <header class="header-bar">
      <div class="header-left">
        <button class="model-switch" type="button">
          鱼 AI Code Lite
          <span>⌄</span>
        </button>
        <span class="header-divider"></span>
        <h1 class="app-name">{{ appInfo?.appName || '网站生成器' }}</h1>
        <a-tag v-if="appInfo?.codeGenType" color="blue" class="code-gen-type-tag">
          {{ formatCodeGenType(appInfo.codeGenType) }}
        </a-tag>
      </div>
      <div class="header-right">
        <a-button shape="circle" aria-label="应用详情" @click="showAppDetail">
          <template #icon>
            <InfoCircleOutlined />
          </template>
        </a-button>
        <a-button
          type="default"
          @click="downloadCode"
          :loading="downloading"
          :disabled="!isOwner"
        >
          <template #icon>
            <DownloadOutlined />
          </template>
          下载代码
        </a-button>
        <a-button type="primary" @click="deployApp" :loading="deploying">
          <template #icon>
            <CloudUploadOutlined />
          </template>
          部署
        </a-button>
      </div>
    </header>

    <div class="main-content">
      <div class="chat-section">
        <div class="messages-container" ref="messagesContainer">
          <div v-if="hasMoreHistory" class="load-more-container">
            <a-button type="link" @click="loadMoreHistory" :loading="loadingHistory" size="small">
              加载更多历史消息
            </a-button>
          </div>
          <div v-if="messages.length === 0 && !isGenerating" class="empty-chat">
            <div class="empty-logo">AI</div>
            <h2>把想法交给鱼 AI</h2>
            <p>描述目标、页面、风格和功能，生成后可在右侧实时预览并继续修改。</p>
          </div>
          <div v-for="(message, index) in messages" :key="index" class="message-item">
            <div v-if="message.type === 'user'" class="user-message">
              <div class="message-content">{{ message.content }}</div>
              <div class="message-avatar">
                <a-avatar :src="loginUserStore.loginUser.userAvatar" />
              </div>
            </div>
            <div v-else class="ai-message">
              <div class="message-avatar">
                <a-avatar :src="aiAvatar" />
              </div>
              <div class="message-content">
                <MarkdownRenderer v-if="message.content" :content="message.content" />
                <div v-if="message.loading" class="loading-indicator">
                  <a-spin size="small" />
                  <span>正在生成和整理代码...</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        <a-alert
          v-if="selectedElementInfo"
          class="selected-element-alert"
          type="info"
          closable
          @close="clearSelectedElement"
        >
          <template #message>
            <div class="selected-element-info">
              <div class="element-header">
                <span class="element-tag">
                  选中元素：{{ selectedElementInfo.tagName.toLowerCase() }}
                </span>
                <span v-if="selectedElementInfo.id" class="element-id">
                  #{{ selectedElementInfo.id }}
                </span>
                <span v-if="selectedElementInfo.className" class="element-class">
                  .{{ selectedElementInfo.className.split(' ').join('.') }}
                </span>
              </div>
              <div class="element-details">
                <div v-if="selectedElementInfo.textContent" class="element-item">
                  内容: {{ selectedElementInfo.textContent.substring(0, 50) }}
                  {{ selectedElementInfo.textContent.length > 50 ? '...' : '' }}
                </div>
                <div v-if="selectedElementInfo.pagePath" class="element-item">
                  页面路径: {{ selectedElementInfo.pagePath }}
                </div>
                <div class="element-item">
                  选择器:
                  <code class="element-selector-code">{{ selectedElementInfo.selector }}</code>
                </div>
              </div>
            </div>
          </template>
        </a-alert>

        <div class="input-container">
          <div class="input-wrapper">
            <a-tooltip v-if="!isOwner" title="无法在别人的作品下对话哦~" placement="top">
              <a-textarea
                v-model:value="userInput"
                :placeholder="getInputPlaceholder()"
                :rows="3"
                :maxlength="1000"
                @keydown.enter.prevent="sendMessage"
                :disabled="isGenerating || !isOwner"
              />
            </a-tooltip>
            <a-textarea
              v-else
              v-model:value="userInput"
              :placeholder="getInputPlaceholder()"
              :rows="3"
              :maxlength="1000"
              @keydown.enter.prevent="sendMessage"
              :disabled="isGenerating"
            />
            <div class="input-actions">
              <a-button shape="circle" aria-label="添加上下文">
                <PlusOutlined />
              </a-button>
              <a-button class="computer-chip">
                <DesktopOutlined />
                云电脑
                <span>新</span>
              </a-button>
              <a-button
                type="primary"
                shape="circle"
                aria-label="发送消息"
                @click="sendMessage"
                :loading="isGenerating"
                :disabled="!isOwner || !userInput.trim()"
              >
                <template #icon>
                  <ArrowUpOutlined />
                </template>
              </a-button>
            </div>
          </div>
        </div>
      </div>

      <div class="preview-section">
        <div class="preview-header">
          <div class="panel-tabs" aria-label="工作区视图">
            <button
              class="panel-tab"
              :class="{ 'panel-tab--active': activeWorkspaceTab === 'preview' }"
              type="button"
              @click="activeWorkspaceTab = 'preview'"
            >
              <DesktopOutlined />
              预览
            </button>
            <button
              class="panel-tab"
              :class="{ 'panel-tab--active': activeWorkspaceTab === 'code' }"
              type="button"
              @click="activeWorkspaceTab = 'code'"
            >
              <CodeOutlined />
              代码
            </button>
          </div>
          <div class="preview-actions">
            <a-button v-if="previewUrl" class="url-pill" @click="openInNewTab">
              <HomeOutlined />
              /
              <ExportOutlined />
            </a-button>
            <a-button
              v-if="isOwner && previewUrl"
              :danger="isEditMode"
              @click="toggleEditMode"
              :class="{ 'edit-mode-active': isEditMode }"
            >
              <template #icon>
                <EditOutlined />
              </template>
              {{ isEditMode ? '退出编辑' : '编辑' }}
            </a-button>
          </div>
        </div>
        <div v-if="activeWorkspaceTab === 'preview'" class="preview-content">
          <div v-if="!previewUrl && !isGenerating" class="preview-placeholder">
            <div class="placeholder-icon">
              <GlobalOutlined />
            </div>
            <h3>等待生成预览</h3>
            <p>网站文件生成完成后会在这里展示，你可以继续对话或进入编辑模式。</p>
          </div>
          <div v-else-if="isGenerating" class="preview-loading">
            <a-spin size="large" />
            <p>正在生成网站...</p>
          </div>
          <iframe
            v-else
            :src="previewUrl"
            class="preview-iframe"
            frameborder="0"
            @load="onIframeLoad"
          ></iframe>
        </div>
        <div v-else class="code-workspace">
          <aside class="code-tree" aria-label="代码文件">
            <div class="code-tree-title">client</div>
            <div class="code-tree-item code-tree-item--open">src</div>
            <div class="code-tree-item">components</div>
            <div class="code-tree-item">pages</div>
            <div class="code-tree-file code-tree-file--active">App.vue</div>
            <div class="code-tree-file">main.ts</div>
            <div class="code-tree-file">index.html</div>
          </aside>
          <section class="code-editor" aria-label="代码预览">
            <div class="code-editor-path">client / src / App.vue</div>
            <pre><code>{{ codePanelContent }}</code></pre>
          </section>
        </div>
      </div>
    </div>

    <AppDetailModal
      v-model:open="appDetailVisible"
      :app="appInfo"
      :show-actions="isOwner || isAdmin"
      @edit="editApp"
      @delete="deleteApp"
    />

    <DeploySuccessModal
      v-model:open="deployModalVisible"
      :deploy-url="deployUrl"
      @open-site="openDeployedSite"
    />
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, nextTick, onUnmounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser'
import {
  getAppVoById,
  deployApp as deployAppApi,
  deleteApp as deleteAppApi,
} from '@/api/appController'
import { listAppChatHistory } from '@/api/chatHistoryController'
import { CodeGenTypeEnum, formatCodeGenType } from '@/utils/codeGenTypes'
import request from '@/request'

import MarkdownRenderer from '@/components/MarkdownRenderer.vue'
import AppDetailModal from '@/components/AppDetailModal.vue'
import DeploySuccessModal from '@/components/DeploySuccessModal.vue'
import aiAvatar from '@/assets/aiAvatar.png'
import { API_BASE_URL, getStaticPreviewUrl } from '@/config/env'
import { VisualEditor, type ElementInfo } from '@/utils/visualEditor'

import {
  ArrowUpOutlined,
  CloudUploadOutlined,
  CodeOutlined,
  DesktopOutlined,
  ExportOutlined,
  GlobalOutlined,
  HomeOutlined,
  InfoCircleOutlined,
  DownloadOutlined,
  EditOutlined,
  PlusOutlined,
} from '@ant-design/icons-vue'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

// 应用信息
const appInfo = ref<API.AppVO>()
const appId = ref<any>()

// 对话相关
interface Message {
  type: 'user' | 'ai'
  content: string
  loading?: boolean
  createTime?: string
}

const messages = ref<Message[]>([])
const userInput = ref('')
const isGenerating = ref(false)
const messagesContainer = ref<HTMLElement>()

// 对话历史相关
const loadingHistory = ref(false)
const hasMoreHistory = ref(false)
const lastCreateTime = ref<string>()
const historyLoaded = ref(false)

// 预览相关
const previewUrl = ref('')
const previewReady = ref(false)
const activeWorkspaceTab = ref<'preview' | 'code'>('preview')
const codePanelContent = computed(() => {
  const type = appInfo.value?.codeGenType ? formatCodeGenType(appInfo.value.codeGenType) : '待生成'
  return [
    '<template>',
    `  <!-- ${appInfo.value?.appName || '应用'} · ${type} -->`,
    '  <router-view />',
    '</template>',
    '',
    '<script setup lang="ts">',
    '// 代码生成完成后，可通过“下载代码”获取完整项目文件。',
    '// 后续接入文件读取接口后，这里将展示真实文件内容。',
    '<' + '/script>',
  ].join('\n')
})

// 部署相关
const deploying = ref(false)
const deployModalVisible = ref(false)
const deployUrl = ref('')

// 下载相关
const downloading = ref(false)

// 可视化编辑相关
const isEditMode = ref(false)
const selectedElementInfo = ref<ElementInfo | null>(null)
const visualEditor = new VisualEditor({
  onElementSelected: (elementInfo: ElementInfo) => {
    selectedElementInfo.value = elementInfo
  },
})

// 权限相关
const isOwner = computed(() => {
  return appInfo.value?.userId === loginUserStore.loginUser.id
})

const isAdmin = computed(() => {
  return loginUserStore.loginUser.userRole === 'admin'
})

// 应用详情相关
const appDetailVisible = ref(false)

const resetPageState = () => {
  messages.value = []
  userInput.value = ''
  isGenerating.value = false
  loadingHistory.value = false
  hasMoreHistory.value = false
  lastCreateTime.value = undefined
  historyLoaded.value = false
  previewUrl.value = ''
  previewReady.value = false
  activeWorkspaceTab.value = 'preview'
  isEditMode.value = false
  selectedElementInfo.value = null
  visualEditor.clearSelection()
}

// 显示应用详情
const showAppDetail = () => {
  appDetailVisible.value = true
}

// 加载对话历史
const loadChatHistory = async (isLoadMore = false) => {
  if (!appId.value || loadingHistory.value) return
  loadingHistory.value = true
  try {
    const params: API.listAppChatHistoryParams = {
      appId: appId.value,
      pageSize: 10,
    }
    // 如果是加载更多，传递最后一条消息的创建时间作为游标
    if (isLoadMore && lastCreateTime.value) {
      params.lastCreateTime = lastCreateTime.value
    }
    const res = await listAppChatHistory(params)
    if (res.data.code === 0 && res.data.data) {
      const chatHistories = res.data.data.records || []
      if (chatHistories.length > 0) {
        // 将对话历史转换为消息格式，并按时间正序排列（老消息在前）
        const historyMessages: Message[] = chatHistories
            .map((chat) => ({
              type: (chat.messageType === 'user' ? 'user' : 'ai') as 'user' | 'ai',
              content: chat.message || '',
              createTime: chat.createTime,
            }))
            .reverse() // 反转数组，让老消息在前
        if (isLoadMore) {
          // 加载更多时，将历史消息添加到开头
          messages.value.unshift(...historyMessages)
        } else {
          // 初始加载，直接设置消息列表
          messages.value = historyMessages
        }
        // 更新游标
        lastCreateTime.value = chatHistories[chatHistories.length - 1]?.createTime
        // 检查是否还有更多历史
        hasMoreHistory.value = chatHistories.length === 10
      } else {
        hasMoreHistory.value = false
      }
      historyLoaded.value = true
    }
  } catch (error) {
    console.error('加载对话历史失败：', error)
    message.error('加载对话历史失败')
  } finally {
    loadingHistory.value = false
  }
}

// 加载更多历史消息
const loadMoreHistory = async () => {
  await loadChatHistory(true)
}

// 获取应用信息
const fetchAppInfo = async () => {
  const id = route.params.id as string
  if (!id) {
    message.error('应用ID不存在')
    router.push('/')
    return
  }

  appId.value = id

  try {
    const res = await getAppVoById({ id: id as unknown as number })
    if (res.data.code === 0 && res.data.data) {
      appInfo.value = res.data.data

      // 先加载对话历史
      await loadChatHistory()
      // 如果有至少2条对话记录，展示对应的网站
      if (messages.value.length >= 2) {
        updatePreview()
      }
      // 检查是否需要自动发送初始提示词
      // 只有在是自己的应用且没有对话历史时才自动发送
      if (
          appInfo.value.initPrompt &&
          isOwner.value &&
          messages.value.length === 0 &&
          historyLoaded.value
      ) {
        await sendInitialMessage(appInfo.value.initPrompt)
      }
    } else {
      message.error('获取应用信息失败')
      router.push('/')
    }
  } catch (error) {
    console.error('获取应用信息失败：', error)
    message.error('获取应用信息失败')
    router.push('/')
  }
}

// 发送初始消息
const sendInitialMessage = async (prompt: string) => {
  // 添加用户消息
  messages.value.push({
    type: 'user',
    content: prompt,
  })

  // 添加AI消息占位符
  const aiMessageIndex = messages.value.length
  messages.value.push({
    type: 'ai',
    content: '',
    loading: true,
  })

  await nextTick()
  scrollToBottom()

  // 开始生成
  isGenerating.value = true
  await generateCode(prompt, aiMessageIndex)
}

// 发送消息
const sendMessage = async () => {
  if (!userInput.value.trim() || isGenerating.value) {
    return
  }

  let message = userInput.value.trim()
  // 如果有选中的元素，将元素信息添加到提示词中
  if (selectedElementInfo.value) {
    let elementContext = `\n\n选中元素信息：`
    if (selectedElementInfo.value.pagePath) {
      elementContext += `\n- 页面路径: ${selectedElementInfo.value.pagePath}`
    }
    elementContext += `\n- 标签: ${selectedElementInfo.value.tagName.toLowerCase()}\n- 选择器: ${selectedElementInfo.value.selector}`
    if (selectedElementInfo.value.textContent) {
      elementContext += `\n- 当前内容: ${selectedElementInfo.value.textContent.substring(0, 100)}`
    }
    message += elementContext
  }
  userInput.value = ''
  // 添加用户消息（包含元素信息）
  messages.value.push({
    type: 'user',
    content: message,
  })

  // 发送消息后，清除选中元素并退出编辑模式
  if (selectedElementInfo.value) {
    clearSelectedElement()
    if (isEditMode.value) {
      toggleEditMode()
    }
  }

  // 添加AI消息占位符
  const aiMessageIndex = messages.value.length
  messages.value.push({
    type: 'ai',
    content: '',
    loading: true,
  })

  await nextTick()
  scrollToBottom()

  // 开始生成
  isGenerating.value = true
  await generateCode(message, aiMessageIndex)
}

// 生成代码 - 使用 EventSource 处理流式响应
const generateCode = async (userMessage: string, aiMessageIndex: number) => {
  let eventSource: EventSource | null = null
  let streamCompleted = false

  try {
    // 获取 axios 配置的 baseURL
    const baseURL = request.defaults.baseURL || API_BASE_URL

    // 构建URL参数
    const params = new URLSearchParams({
      appId: appId.value || '',
      message: userMessage,
    })

    const url = `${baseURL}/app/chat/gen/code?${params}`

    // 创建 EventSource 连接
    eventSource = new EventSource(url, {
      withCredentials: true,
    })

    let fullContent = ''

    // 处理接收到的消息
    eventSource.onmessage = function (event) {
      if (streamCompleted) return

      try {
        // 解析JSON包装的数据
        const parsed = JSON.parse(event.data)
        const content = parsed.d

        // 拼接内容
        if (content !== undefined && content !== null) {
          fullContent += content
          messages.value[aiMessageIndex].content = fullContent
          messages.value[aiMessageIndex].loading = false
          scrollToBottom()
        }
      } catch (error) {
        console.error('解析消息失败:', error)
        handleError(error, aiMessageIndex)
      }
    }

    // 处理done事件
    eventSource.addEventListener('done', function () {
      if (streamCompleted) return

      streamCompleted = true
      isGenerating.value = false
      eventSource?.close()

      // 延迟更新预览，确保后端已完成处理
      setTimeout(async () => {
        await fetchAppInfo()
        updatePreview()
      }, 1000)
    })

    // 处理错误
    eventSource.onerror = function () {
      if (streamCompleted || !isGenerating.value) return
      // 检查是否是正常的连接关闭
      if (eventSource?.readyState === EventSource.CONNECTING) {
        streamCompleted = true
        isGenerating.value = false
        eventSource?.close()

        setTimeout(async () => {
          await fetchAppInfo()
          updatePreview()
        }, 1000)
      } else {
        handleError(new Error('SSE连接错误'), aiMessageIndex)
      }
    }
  } catch (error) {
    console.error('创建 EventSource 失败：', error)
    handleError(error, aiMessageIndex)
  }
}

// 错误处理函数
const handleError = (error: unknown, aiMessageIndex: number) => {
  console.error('生成代码失败：', error)
  messages.value[aiMessageIndex].content = '抱歉，生成过程中出现了错误，请重试。'
  messages.value[aiMessageIndex].loading = false
  message.error('生成失败，请重试')
  isGenerating.value = false
}

// 更新预览
const updatePreview = () => {
  if (appId.value) {
    const codeGenType = appInfo.value?.codeGenType || CodeGenTypeEnum.HTML
    const newPreviewUrl = getStaticPreviewUrl(codeGenType, appId.value)
    previewUrl.value = newPreviewUrl
    previewReady.value = true
  }
}

// 滚动到底部
const scrollToBottom = () => {
  if (messagesContainer.value) {
    messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
  }
}

// 下载代码
const downloadCode = async () => {
  if (!appId.value) {
    message.error('应用ID不存在')
    return
  }
  downloading.value = true
  try {
    const API_BASE_URL = request.defaults.baseURL || ''
    const url = `${API_BASE_URL}/app/download/${appId.value}`
    const response = await fetch(url, {
      method: 'GET',
      credentials: 'include',
    })
    if (!response.ok) {
      throw new Error(`下载失败: ${response.status}`)
    }
    // 获取文件名
    const contentDisposition = response.headers.get('Content-Disposition')
    const fileName = contentDisposition?.match(/filename="(.+)"/)?.[1] || `app-${appId.value}.zip`
    // 下载文件
    const blob = await response.blob()
    const downloadUrl = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = downloadUrl
    link.download = fileName
    link.click()
    // 清理
    URL.revokeObjectURL(downloadUrl)
    message.success('代码下载成功')
  } catch (error) {
    console.error('下载失败：', error)
    message.error('下载失败，请重试')
  } finally {
    downloading.value = false
  }
}

// 部署应用
const deployApp = async () => {
  if (!appId.value) {
    message.error('应用ID不存在')
    return
  }

  deploying.value = true
  try {
    const res = await deployAppApi({
      appId: appId.value as unknown as number,
    })

    if (res.data.code === 0 && res.data.data) {
      deployUrl.value = res.data.data
      deployModalVisible.value = true
      message.success('部署成功')
    } else {
      message.error('部署失败：' + res.data.message)
    }
  } catch (error) {
    console.error('部署失败：', error)
    message.error('部署失败，请重试')
  } finally {
    deploying.value = false
  }
}

// 在新窗口打开预览
const openInNewTab = () => {
  if (previewUrl.value) {
    window.open(previewUrl.value, '_blank')
  }
}

// 打开部署的网站
const openDeployedSite = () => {
  if (deployUrl.value) {
    window.open(deployUrl.value, '_blank')
  }
}

// iframe加载完成
const onIframeLoad = () => {
  previewReady.value = true
  const iframe = document.querySelector('.preview-iframe') as HTMLIFrameElement
  if (iframe) {
    visualEditor.init(iframe)
    visualEditor.onIframeLoad()
  }
}

// 编辑应用
const editApp = () => {
  if (appInfo.value?.id) {
    router.push(`/app/edit/${appInfo.value.id}`)
  }
}

// 删除应用
const deleteApp = async () => {
  if (!appInfo.value?.id) return

  try {
    const res = await deleteAppApi({ id: appInfo.value.id })
    if (res.data.code === 0) {
      message.success('删除成功')
      appDetailVisible.value = false
      router.push('/')
    } else {
      message.error('删除失败：' + res.data.message)
    }
  } catch (error) {
    console.error('删除失败：', error)
    message.error('删除失败')
  }
}

// 可视化编辑相关函数
const toggleEditMode = () => {
  // 检查 iframe 是否已经加载
  const iframe = document.querySelector('.preview-iframe') as HTMLIFrameElement
  if (!iframe) {
    message.warning('请等待页面加载完成')
    return
  }
  // 确保 visualEditor 已初始化
  if (!previewReady.value) {
    message.warning('请等待页面加载完成')
    return
  }
  const newEditMode = visualEditor.toggleEditMode()
  isEditMode.value = newEditMode
}

const clearSelectedElement = () => {
  selectedElementInfo.value = null
  visualEditor.clearSelection()
}

const getInputPlaceholder = () => {
  if (selectedElementInfo.value) {
    return `正在编辑 ${selectedElementInfo.value.tagName.toLowerCase()} 元素，描述您想要的修改...`
  }
  return '请描述你想生成的网站，越详细效果越好哦'
}

// 页面加载时获取应用信息
onMounted(() => {
  fetchAppInfo()

  // 监听 iframe 消息
  window.addEventListener('message', (event) => {
    visualEditor.handleIframeMessage(event)
  })
})

watch(
  () => route.params.id,
  async (newId, oldId) => {
    if (!newId || newId === oldId) {
      return
    }
    resetPageState()
    await fetchAppInfo()
  },
)

// 清理资源
onUnmounted(() => {
  // EventSource 会在组件卸载时自动清理
})
</script>

<style scoped>
#appChatPage {
  height: 100vh;
  display: flex;
  flex-direction: column;
  padding: 10px 10px 10px 0;
  background: var(--manus-bg);
  overflow: hidden;
}

.header-bar {
  height: 44px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 12px 8px 18px;
}

.header-left,
.header-right {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 8px;
}

.model-switch {
  border: 0;
  background: transparent;
  color: var(--manus-text);
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 16px;
  font-weight: 650;
  white-space: nowrap;
}

.model-switch span,
.header-divider {
  color: var(--manus-text-muted);
}

.header-divider {
  width: 1px;
  height: 18px;
  background: var(--manus-border);
}

.app-name {
  margin: 0;
  max-width: 32vw;
  color: var(--manus-text);
  font-size: 14px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.code-gen-type-tag {
  margin-inline-end: 0;
  font-size: 12px;
}

.main-content {
  min-height: 0;
  flex: 1;
  display: grid;
  grid-template-columns: minmax(420px, 0.9fr) minmax(520px, 1.25fr);
  gap: 10px;
  overflow: hidden;
}

.chat-section,
.preview-section {
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--manus-border);
  border-radius: var(--manus-radius-lg);
  background: var(--manus-surface);
}

.chat-section {
  border-color: transparent;
  background: transparent;
}

.messages-container {
  min-height: 0;
  flex: 1;
  padding: 14px 18px;
  overflow-y: auto;
  scroll-behavior: smooth;
}

.empty-chat {
  min-height: 42vh;
  display: grid;
  place-items: center;
  align-content: center;
  gap: 10px;
  text-align: center;
  color: var(--manus-text-muted);
}

.empty-chat h2 {
  margin: 0;
  color: var(--manus-text);
  font-size: 24px;
}

.empty-chat p {
  max-width: 360px;
  margin: 0;
}

.empty-logo {
  width: 44px;
  height: 44px;
  border-radius: 14px;
  display: grid;
  place-items: center;
  background: var(--manus-surface);
  border: 1px solid var(--manus-border);
  color: var(--manus-text);
  font-weight: 700;
}

.message-item {
  margin-bottom: 16px;
}

.user-message,
.ai-message {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.user-message {
  justify-content: flex-end;
}

.ai-message {
  justify-content: flex-start;
}

.message-content {
  max-width: min(72%, 620px);
  padding: 10px 13px;
  border-radius: 12px;
  line-height: 1.65;
  word-break: break-word;
  box-shadow: var(--manus-shadow-sm);
}

.user-message .message-content {
  order: 1;
  background: var(--manus-surface);
  border: 1px solid var(--manus-border);
  color: var(--manus-text);
}

.user-message .message-avatar {
  order: 2;
}

.ai-message .message-content {
  background: transparent;
  box-shadow: none;
  color: var(--manus-text);
  padding: 2px 0;
}

.message-avatar {
  flex: none;
}

.loading-indicator {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  border-radius: 999px;
  background: #fff7e6;
  color: #b26a00;
  padding: 5px 10px;
  font-size: 13px;
}

.load-more-container {
  text-align: center;
  padding: 8px 0 14px;
}

.selected-element-alert {
  flex: none;
  margin: 0 18px 10px;
  border-radius: var(--manus-radius-md);
}

.selected-element-info {
  line-height: 1.5;
}

.element-header {
  margin-bottom: 6px;
}

.element-tag,
.element-selector-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}

.element-tag {
  color: var(--manus-accent);
  font-weight: 700;
}

.element-id {
  color: #16a34a;
  margin-left: 4px;
}

.element-class {
  color: #a16207;
  margin-left: 4px;
}

.element-item {
  margin-bottom: 4px;
  color: var(--manus-text-muted);
  font-size: 13px;
}

.element-selector-code {
  background: var(--manus-surface-soft);
  color: #d73a49;
  padding: 2px 5px;
  border-radius: 4px;
  border: 1px solid var(--manus-border);
}

.input-container {
  flex: none;
  padding: 10px 18px 0;
}

.input-wrapper {
  position: relative;
  padding: 10px;
  border: 1px solid var(--manus-border-strong);
  border-radius: 18px;
  background: var(--manus-surface);
  box-shadow: var(--manus-shadow-sm);
}

.input-wrapper .ant-input {
  min-height: 66px;
  padding: 0 0 8px;
  border: 0 !important;
  resize: none;
  box-shadow: none !important;
}

.input-actions {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 8px;
}

.computer-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.computer-chip span {
  color: var(--manus-accent);
  font-size: 12px;
}

.preview-section {
  background: var(--manus-surface);
}

.preview-header {
  min-height: 48px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 8px;
  border-bottom: 1px solid var(--manus-border);
  background: rgba(255, 255, 255, 0.78);
}

.panel-tabs,
.preview-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.panel-tab {
  height: 32px;
  border: 1px solid var(--manus-border);
  border-radius: var(--manus-radius-sm);
  background: var(--manus-surface);
  color: var(--manus-text-muted);
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 0 12px;
  font-weight: 600;
}

.panel-tab--active {
  background: var(--manus-primary);
  border-color: var(--manus-primary);
  color: #fff;
}

.url-pill {
  min-width: 180px;
  justify-content: space-between;
  color: var(--manus-text-muted);
}

.preview-content {
  min-height: 0;
  flex: 1;
  position: relative;
  overflow: hidden;
  background: #f9f9f7;
}

.preview-placeholder,
.preview-loading {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10px;
  padding: 28px;
  color: var(--manus-text-muted);
  text-align: center;
}

.preview-placeholder h3 {
  margin: 0;
  color: var(--manus-text);
  font-size: 18px;
}

.preview-placeholder p,
.preview-loading p {
  max-width: 340px;
  margin: 0;
}

.placeholder-icon {
  width: 54px;
  height: 54px;
  border-radius: 16px;
  display: grid;
  place-items: center;
  background: var(--manus-surface);
  border: 1px solid var(--manus-border);
  color: var(--manus-text-muted);
  font-size: 24px;
}

.preview-iframe {
  width: 100%;
  height: 100%;
  border: none;
  background: #fff;
}

.code-workspace {
  min-height: 0;
  flex: 1;
  display: grid;
  grid-template-columns: 180px 1fr;
  background: var(--manus-surface);
}

.code-tree {
  min-width: 0;
  overflow: auto;
  padding: 12px 8px;
  border-right: 1px solid var(--manus-border);
  background: #f8f8f6;
  color: var(--manus-text-muted);
  font-size: 13px;
}

.code-tree-title {
  padding: 7px 8px;
  color: var(--manus-text);
  font-weight: 700;
}

.code-tree-item,
.code-tree-file {
  height: 30px;
  border-radius: var(--manus-radius-sm);
  display: flex;
  align-items: center;
  padding: 0 8px;
}

.code-tree-item {
  font-weight: 600;
}

.code-tree-item::before {
  content: '›';
  margin-right: 6px;
}

.code-tree-item--open::before {
  content: '⌄';
}

.code-tree-file {
  padding-left: 26px;
}

.code-tree-file--active {
  background: #e9e9e6;
  color: var(--manus-text);
  font-weight: 600;
}

.code-editor {
  min-width: 0;
  min-height: 0;
  overflow: auto;
  background: #fcfcfb;
}

.code-editor-path {
  height: 34px;
  display: flex;
  align-items: center;
  padding: 0 14px;
  border-bottom: 1px solid var(--manus-border);
  color: var(--manus-text-muted);
  font-size: 12px;
}

.code-editor pre {
  margin: 0;
  padding: 18px;
  color: #1f2937;
  font-size: 13px;
  line-height: 1.65;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}

.edit-mode-active {
  background: #fff7e6 !important;
  border-color: #ffd591 !important;
  color: #ad6800 !important;
}

@media (max-width: 1180px) {
  .main-content {
    grid-template-columns: 1fr;
  }

  .preview-section {
    min-height: 52vh;
  }
}

@media (max-width: 900px) {
  #appChatPage {
    height: calc(100vh - 64px);
    padding: 8px;
  }

  .header-bar {
    padding: 0 0 8px;
  }

  .header-left {
    flex-wrap: wrap;
  }

  .app-name {
    max-width: 60vw;
  }

  .header-right {
    display: none;
  }

  .messages-container,
  .input-container {
    padding-left: 8px;
    padding-right: 8px;
  }

  .message-content {
    max-width: 84%;
  }

  .preview-header {
    flex-wrap: wrap;
  }

  .url-pill {
    min-width: 0;
  }

  .code-workspace {
    grid-template-columns: 1fr;
  }

  .code-tree {
    display: none;
  }
}
</style>
