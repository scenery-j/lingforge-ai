<template>
  <div id="appChatPage">
    <header class="header-bar">
      <div class="header-left">
        <button class="model-switch" type="button">
          <span class="model-dot"></span>
          灵构 AI Studio
          <span>⌄</span>
        </button>
        <span class="header-divider"></span>
        <div class="app-title-group">
          <h1 class="app-name">{{ appInfo?.appName || '灵构工作台' }}</h1>
          <span v-if="appInfo?.codeGenType" class="code-gen-type-tag">
            {{ formatCodeGenType(appInfo.codeGenType) }}
          </span>
        </div>
      </div>
      <div class="header-right">
        <a-button shape="circle" aria-label="应用详情" @click="showAppDetail">
          <template #icon>
            <InfoCircleOutlined />
          </template>
        </a-button>
        <a-button type="default" @click="downloadCode" :loading="downloading" :disabled="!isOwner">
          <template #icon>
            <DownloadOutlined />
          </template>
          下载代码
        </a-button>
        <a-button type="primary" @click="deployApp" :loading="deploying" :disabled="!isOwner">
          <template #icon>
            <CloudUploadOutlined />
          </template>
          部署
        </a-button>
      </div>
    </header>

    <div
      ref="mainContentRef"
      class="main-content"
      :style="{ '--chat-panel-width': `${chatPanelWidth}px` }"
    >
      <div class="chat-section">
        <div class="messages-container" ref="messagesContainer">
          <div v-if="hasMoreHistory" class="load-more-container">
            <a-button type="link" @click="loadMoreHistory" :loading="loadingHistory" size="small">
              加载更多历史消息
            </a-button>
          </div>
          <div v-if="messages.length === 0 && !isGenerating" class="empty-chat">
            <BrandMark class="empty-logo" variant="ai" :size="58" />
            <h2>把想法交给灵构 AI</h2>
            <p>描述目标、页面、风格和功能，生成后可在右侧实时预览并继续修改。</p>
          </div>
          <div v-for="message in messages" :key="message.id" class="message-item">
            <div v-if="message.type === 'user'" class="user-message">
              <div class="message-content">
                <MarkdownRenderer :content="message.content" />
              </div>
              <div class="message-avatar">
                <a-avatar v-if="loginUserStore.loginUser.userAvatar" :src="loginUserStore.loginUser.userAvatar" />
                <BrandMark v-else variant="user" :size="36" />
              </div>
            </div>
            <div v-else class="ai-message">
              <div class="message-avatar">
                <BrandMark variant="ai" :size="36" />
              </div>
              <div class="message-content" :class="{ 'message-content--report': message.reportItems?.length }">
                <div v-if="message.reportItems?.length" class="generation-report">
                  <MarkdownRenderer
                    v-if="message.content"
                    class="report-stream-content"
                    :content="message.content"
                  />
                  <template v-for="item in message.reportItems" :key="item.id">
                    <p v-if="item.type === 'intro'" class="report-intro">{{ item.text }}</p>
                    <div v-else-if="item.type === 'step'" class="report-step">
                      <div class="report-step-title">STEP {{ item.stepNo }}: {{ item.title }}</div>
                      <MarkdownRenderer
                        v-if="item.detail"
                        class="report-step-summary"
                        :content="item.detail"
                      />
                    </div>
                    <div v-else-if="item.type === 'file'" class="report-file">
                      <EditOutlined class="report-file-icon" />
                      <span v-if="item.action" class="report-file-action">{{ formatFileAction(item.action) }}</span>
                      <span class="report-file-name">{{ item.fileName }}</span>
                      <span class="report-file-path">{{ item.path }}</span>
                    </div>
                    <p v-else class="report-text">{{ item.text }}</p>
                  </template>
                </div>
                <MarkdownRenderer v-else-if="message.content" :content="message.content" />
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
                <span class="element-tag">选中元素：{{ selectedElementInfo.tagName.toLowerCase() }}</span>
                <span v-if="selectedElementInfo.id" class="element-id">#{{ selectedElementInfo.id }}</span>
                <span v-if="selectedElementInfo.className" class="element-class">.{{ selectedElementInfo.className.split(' ').join('.') }}</span>
              </div>
              <div class="element-details">
                <div v-if="selectedElementInfo.sourceLoc" class="element-item">
                  源码位置: {{ selectedElementInfo.sourceLoc }}
                </div>
                <div v-if="selectedElementInfo.textContent" class="element-item">
                  内容: {{ selectedElementInfo.textContent.substring(0, 50) }}{{ selectedElementInfo.textContent.length > 50 ? '...' : '' }}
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

      <div
        class="workspace-resizer"
        :class="{ 'workspace-resizer--dragging': isResizingWorkspace }"
        role="separator"
        aria-label="调整聊天区宽度"
        aria-orientation="vertical"
        :aria-valuenow="Math.round(chatPanelWidth)"
        :aria-valuemin="CHAT_PANEL_MIN_WIDTH"
        :aria-valuemax="CHAT_PANEL_MAX_WIDTH"
        tabindex="0"
        @pointerdown="startWorkspaceResize"
        @mousedown="startWorkspaceMouseResize"
        @keydown="handleWorkspaceResizeKeydown"
      ></div>

      <div class="preview-section">
        <div class="preview-header">
          <div class="panel-tabs" aria-label="工作区视图">
            <button
              class="panel-tab"
              :class="{ 'panel-tab--active': activeWorkspaceTab === 'preview' }"
              type="button"
              :disabled="isGenerating"
              @click="switchWorkspaceTab('preview')"
            >
              <DesktopOutlined />
              预览
            </button>
            <button
              class="panel-tab"
              :class="{ 'panel-tab--active': activeWorkspaceTab === 'code' }"
              type="button"
              :disabled="!canAccessCodeWorkspace"
              @click="switchWorkspaceTab('code')"
            >
              <CodeOutlined />
              代码
            </button>
          </div>
          <div class="preview-actions">
            <a-button v-if="previewUrl" class="url-pill" @click="openInNewTab">
              <HomeOutlined />
              <span>/</span>
              <ExportOutlined />
            </a-button>
            <a-button v-if="isOwner && previewUrl" :danger="isEditMode" @click="toggleEditMode" :class="{ 'edit-mode-active': isEditMode }">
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
          <div v-if="!canAccessCodeWorkspace" class="code-tree-empty">
            仅应用创建者或管理员可查看项目源码。
          </div>
          <template v-else>
          <aside class="code-tree" aria-label="代码文件">
            <div class="code-tree-header">
              <div class="code-tree-title">代码文件</div>
              <a-button size="small" type="link" @click="reloadCodeTree" :loading="loadingCodeTree">刷新</a-button>
            </div>
            <div v-if="!codeTree.length" class="code-tree-empty">暂无代码文件</div>
            <div v-else class="code-tree-list">
              <CodeTreeNode
                v-for="node in codeTree"
                :key="node.path"
                :node="node"
                :active-path="selectedFilePath"
                @select="selectCodeFile"
              />
            </div>
          </aside>
          <section class="code-editor" aria-label="代码预览">
            <div class="code-editor-header">
              <div>
                <div class="code-editor-path">{{ selectedFilePath || '请选择文件' }}</div>
                <div class="code-editor-meta">{{ currentFileMeta }}</div>
              </div>
              <a-button size="small" @click="reloadCurrentFile" :disabled="!selectedFilePath">重新加载</a-button>
            </div>
            <div class="code-editor-body">
              <div v-if="loadingCodeContent" class="code-loading">
                <a-spin />
                <span>正在加载文件内容...</span>
              </div>
              <CodeMirrorViewer
                v-else
                :content="selectedFileContent"
                :language="selectedFileLanguage"
              />
            </div>
          </section>
          </template>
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
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser'
import {
  getAppVoById,
  deployApp as deployAppApi,
  deleteApp as deleteAppApi,
  getAppCodeFileContent,
  getGenerationStatus,
  listAppCodeTree,
} from '@/api/appController'
import { listAppChatHistory } from '@/api/chatHistoryController'
import { CodeGenTypeEnum, formatCodeGenType } from '@/utils/codeGenTypes'
import request from '@/request'
import MarkdownRenderer from '@/components/MarkdownRenderer.vue'
import CodeMirrorViewer from '@/components/CodeMirrorViewer.vue'
import CodeTreeNode from '@/components/CodeTreeNode.vue'
import AppDetailModal from '@/components/AppDetailModal.vue'
import DeploySuccessModal from '@/components/DeploySuccessModal.vue'
import BrandMark from '@/components/BrandMark.vue'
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

const appInfo = ref<API.AppVO>()
const appId = ref<string>('')

interface ChatMessage {
  id: string
  type: 'user' | 'ai'
  content: string
  reportItems?: GenerationReportItem[]
  loading?: boolean
  createTime?: string
}

type GenerationReportItem =
  | { id: string; type: 'intro'; text: string }
  | { id: string; type: 'step'; stepNo: number; title: string; detail?: string }
  | { id: string; type: 'file'; fileName: string; path: string; action?: FileChangeAction }
  | { id: string; type: 'text'; text: string }

type GenerationReportInput =
  | { type: 'intro'; text: string }
  | { type: 'step'; stepNo: number; title: string; detail?: string }
  | { type: 'file'; fileName: string; path: string; action?: FileChangeAction }
  | { type: 'text'; text: string }

type FileChangeAction = 'create' | 'write' | 'modify' | 'delete'

interface WorkflowEventPayload {
  eventType?: 'message_delta' | 'step' | 'step_detail' | 'file_changed' | 'done' | 'error'
  d?: string
  stepNo?: number
  payload?: {
    title?: string
    stepNo?: number
    action?: FileChangeAction
    path?: string
    message?: string
  }
}

interface CodeFileNode {
  name?: string
  path?: string
  directory?: boolean
  previewable?: boolean
  language?: string
  size?: number
  children?: CodeFileNode[]
}

const messages = ref<ChatMessage[]>([])
const userInput = ref('')
const isGenerating = ref(false)
const mainContentRef = ref<HTMLElement>()
const messagesContainer = ref<HTMLElement>()
const loadingHistory = ref(false)
const hasMoreHistory = ref(false)
const lastCreateTime = ref<string>()
const historyLoaded = ref(false)
const previewUrl = ref('')
const previewReady = ref(false)
const activeWorkspaceTab = ref<'preview' | 'code'>('preview')
const deploying = ref(false)
const deployModalVisible = ref(false)
const deployUrl = ref('')
const downloading = ref(false)
const isEditMode = ref(false)
const selectedElementInfo = ref<ElementInfo | null>(null)
const appDetailVisible = ref(false)
const codeTree = ref<CodeFileNode[]>([])
const selectedFilePath = ref('')
const selectedFileContent = ref('')
const selectedFileLanguage = ref('text')
const selectedFileName = ref('')
const loadingCodeTree = ref(false)
const loadingCodeContent = ref(false)
const hasLoadedInitialHistory = ref(false)
const generationStatus = ref<API.AppGenerationStatusVO>()
const CHAT_PANEL_MIN_WIDTH = 320
const CHAT_PANEL_MAX_WIDTH = 900
const chatPanelWidth = ref(520)
const isResizingWorkspace = ref(false)
let reportSequence = 0
let activeEventSource: EventSource | null = null
let resizeStartX = 0
let resizeStartWidth = 0

const visualEditor = new VisualEditor({
  onElementSelected: (elementInfo: ElementInfo) => {
    selectedElementInfo.value = elementInfo
  },
})

const isOwner = computed(() => appInfo.value?.userId === loginUserStore.loginUser.id)
const isAdmin = computed(() => loginUserStore.loginUser.userRole === 'admin')
const canAccessCodeWorkspace = computed(() => isOwner.value || isAdmin.value)

const currentFileMeta = computed(() => {
  if (!selectedFilePath.value) return '请选择一个文件查看内容'
  const parts = []
  if (selectedFileName.value) parts.push(selectedFileName.value)
  if (selectedFileLanguage.value && selectedFileLanguage.value !== 'text') parts.push(selectedFileLanguage.value)
  return parts.length ? parts.join(' · ') : '文本文件'
})

const switchWorkspaceTab = (tab: 'preview' | 'code') => {
  if (tab === 'preview' && isGenerating.value) {
    message.info('应用生成中，先在代码区查看实时写入内容')
    return
  }
  if (tab === 'code' && !canAccessCodeWorkspace.value) {
    message.info('仅应用创建者或管理员可查看源码')
    return
  }
  activeWorkspaceTab.value = tab
}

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
  selectedFilePath.value = ''
  selectedFileContent.value = ''
  selectedFileLanguage.value = 'text'
  selectedFileName.value = ''
  codeTree.value = []
  hasLoadedInitialHistory.value = false
  generationStatus.value = undefined
  activeEventSource?.close()
  activeEventSource = null
  visualEditor.clearSelection()
}

const normalizeHistoryMessage = (chat: API.ChatHistory): ChatMessage => {
  const displayText = chat.displayText || chat.message || ''
  return {
    id: String(chat.id || `${chat.messageType}-${chat.createTime}`),
    type: chat.messageType === 'user' ? 'user' : 'ai',
    content: displayText,
    createTime: chat.createTime,
  }
}

const loadChatHistory = async (isLoadMore = false) => {
  if (!appId.value || loadingHistory.value) return
  loadingHistory.value = true
  try {
    const params: API.listAppChatHistoryParams = {
      appId: appId.value,
      pageSize: 10,
    }
    if (isLoadMore && lastCreateTime.value) {
      params.lastCreateTime = lastCreateTime.value
    }
    const res = await listAppChatHistory(params)
    if (res.data.code === 0 && res.data.data) {
      const chatHistories = res.data.data.records || []
      const historyMessages = chatHistories.map(normalizeHistoryMessage).reverse()
      if (isLoadMore) {
        messages.value.unshift(...historyMessages)
      } else {
        messages.value = historyMessages
      }
      lastCreateTime.value = chatHistories[chatHistories.length - 1]?.createTime
      hasMoreHistory.value = chatHistories.length === 10
      historyLoaded.value = true
      if (!isLoadMore) {
        hasLoadedInitialHistory.value = true
      }
    }
  } catch (error) {
    console.error('加载对话历史失败：', error)
    message.error('加载对话历史失败')
  } finally {
    loadingHistory.value = false
  }
}

const loadMoreHistory = async () => {
  await loadChatHistory(true)
}

const loadGenerationStatus = async () => {
  if (!appId.value || !isOwner.value) {
    generationStatus.value = undefined
    return undefined
  }
  // 页面进入时先问后端真实生成状态，不能只用 messages.length 判断是否首次生成。
  // 刷新会清空本地消息数组，但不会代表项目未生成或后端没有运行中会话。
  const res = await getGenerationStatus({ appId: appId.value as any })
  if (res.data.code === 0) {
    generationStatus.value = res.data.data
    return res.data.data
  }
  throw new Error(res.data.message || '获取应用生成状态失败')
}

const fetchAppInfo = async () => {
  const id = route.params.id as string
  if (!id) {
    message.error('应用ID不存在')
    router.push('/')
    return
  }
  appId.value = id
  try {
    const res = await getAppVoById({ id: id as any })
    if (res.data.code === 0 && res.data.data) {
      appInfo.value = res.data.data
      const status = await loadGenerationStatus()
      if (loginUserStore.loginUser?.id && !hasLoadedInitialHistory.value) {
        try {
          await loadChatHistory()
        } catch (error) {
          console.warn('对话历史加载失败，已忽略：', error)
        }
      }
      if (messages.value.length >= 2 || status?.generated || status?.historyReady) {
        updatePreview()
      }
      // 三态入口规则：
      // generated/historyReady 只读历史和代码树；running 订阅已有会话；
      // 只有 not_started 才发送初始 prompt 启动真实生成。
      if (status?.generating && appInfo.value.initPrompt && isOwner.value) {
        await subscribeRunningGeneration(appInfo.value.initPrompt)
      } else if (
        status?.status === 'not_started'
        && appInfo.value.initPrompt
        && isOwner.value
        && messages.value.length === 0
        && historyLoaded.value
      ) {
        await sendInitialMessage(appInfo.value.initPrompt)
      }
      if (appInfo.value.codeGenType === CodeGenTypeEnum.VUE_PROJECT && canAccessCodeWorkspace.value) {
        reloadCodeTree().catch((error) => {
          console.warn('加载代码树失败，已降级处理：', error)
        })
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

const showAppDetail = () => {
  appDetailVisible.value = true
}

const addMessage = (type: 'user' | 'ai', content: string, loading = false) => {
  const id = `${Date.now()}-${Math.random().toString(36).slice(2)}`
  messages.value.push({ id, type, content, loading, reportItems: type === 'ai' ? [] : undefined })
  return messages.value.length - 1
}

const sendInitialMessage = async (prompt: string) => {
  addMessage('user', prompt)
  const aiMessageIndex = addMessage('ai', '', true)
  await nextTick()
  scrollToBottom()
  isGenerating.value = true
  activeWorkspaceTab.value = 'code'
  await generateCode(prompt, aiMessageIndex)
}

const subscribeRunningGeneration = async (prompt: string) => {
  if (isGenerating.value) return
  if (messages.value.length === 0) {
    addMessage('user', prompt)
  }
  // running 状态下这里仍然连接 /app/chat，但后端会复用 app 级运行中会话：
  // 先 replay 已发生事件，再继续推送后续事件，不会启动第二次生成。
  const aiMessageIndex = addMessage('ai', '', true)
  await nextTick()
  scrollToBottom()
  isGenerating.value = true
  activeWorkspaceTab.value = 'code'
  await generateCode(prompt, aiMessageIndex)
}

const sendMessage = async () => {
  if (!userInput.value.trim() || isGenerating.value) return
  let messageText = userInput.value.trim()
  if (selectedElementInfo.value) {
    let elementContext = `\n\n选中元素信息：`
    if (selectedElementInfo.value.sourceLoc) {
      elementContext += `\n- 源码位置: ${selectedElementInfo.value.sourceLoc}`
    } else {
      elementContext += `\n- 源码位置: 未获取到，将尝试自动定位`
    }
    if (selectedElementInfo.value.pagePath) {
      elementContext += `\n- 页面路径: ${selectedElementInfo.value.pagePath}`
    }
    elementContext += `\n- 标签: ${selectedElementInfo.value.tagName.toLowerCase()}\n- 选择器: ${selectedElementInfo.value.selector}`
    if (selectedElementInfo.value.className) {
      elementContext += `\n- class: ${selectedElementInfo.value.className}`
    }
    if (selectedElementInfo.value.textContent) {
      elementContext += `\n- 当前内容: ${selectedElementInfo.value.textContent.substring(0, 100)}`
    }
    if (selectedElementInfo.value.computedStyle) {
      const style = selectedElementInfo.value.computedStyle
      const styleSummary = [
        style.color ? `color=${style.color}` : '',
        style.backgroundColor ? `backgroundColor=${style.backgroundColor}` : '',
        style.fontSize ? `fontSize=${style.fontSize}` : '',
        style.fontWeight ? `fontWeight=${style.fontWeight}` : '',
        style.textAlign ? `textAlign=${style.textAlign}` : '',
        style.margin ? `margin=${style.margin}` : '',
        style.padding ? `padding=${style.padding}` : '',
        style.width ? `width=${style.width}` : '',
        style.height ? `height=${style.height}` : '',
      ].filter(Boolean).join(', ')
      if (styleSummary) {
        elementContext += `\n- 样式摘要: ${styleSummary}`
      }
    }
    messageText += elementContext
  }
  userInput.value = ''
  addMessage('user', messageText)
  if (selectedElementInfo.value) {
    clearSelectedElement()
    if (isEditMode.value) {
      toggleEditMode()
    }
  }
  const aiMessageIndex = addMessage('ai', '', true)
  await nextTick()
  scrollToBottom()
  isGenerating.value = true
  await generateCode(messageText, aiMessageIndex)
}

const appendAiContent = (index: number, content: string) => {
  const messageItem = messages.value[index]
  if (!messageItem) return
  messageItem.content += content
  messageItem.loading = false
}

const replaceAiContent = (index: number, content: string) => {
  const messageItem = messages.value[index]
  if (!messageItem) return
  messageItem.content = content
  messageItem.loading = false
}

const appendReportItem = (index: number, item: GenerationReportInput) => {
  const messageItem = messages.value[index]
  if (!messageItem) return
  messageItem.reportItems ||= []
  const reportItem = { ...item, id: `report-${Date.now()}-${reportSequence++}` } as GenerationReportItem
  messageItem.reportItems.push(reportItem)
  messageItem.loading = false
  return reportItem
}

const ensureReportIntro = (index: number) => {
  const messageItem = messages.value[index]
  if (!messageItem || messageItem.reportItems?.some((item) => item.type === 'intro')) return
  appendReportItem(index, {
    type: 'intro',
    text: `我将为您创建「${appInfo.value?.appName || '这个应用'}」，并按步骤完成项目文件。`,
  })
}

const normalizeStepTitle = (content: string) => {
  return content
    .replace(/[#：:\n]/g, ' ')
    .replace(/STEP\s*\d+/i, '')
    .trim()
}

const appendStepFromEvent = (index: number, payload: WorkflowEventPayload) => {
  const stepNo = payload.stepNo || payload.payload?.stepNo
  if (!stepNo) return
  const title = normalizeStepTitle(payload.payload?.title || payload.d || '')
  const messageItem = messages.value[index]
  const existingStep = messageItem?.reportItems?.find((item) => item.type === 'step' && item.stepNo === stepNo)
  if (existingStep?.type === 'step') {
    existingStep.title = title || existingStep.title
    return
  }
  appendReportItem(index, {
    type: 'step',
    stepNo,
    title: title || '处理项目任务',
  })
}

const appendStepDetailFromEvent = (index: number, payload: WorkflowEventPayload) => {
  const stepNo = payload.stepNo || payload.payload?.stepNo
  const content = payload.d || ''
  if (!stepNo || !content) return
  const messageItem = messages.value[index]
  const stepItem = messageItem?.reportItems?.find((item) => item.type === 'step' && item.stepNo === stepNo)
  if (stepItem?.type !== 'step') return
  stepItem.detail = `${stepItem.detail || ''}${content}`
}

const formatFileAction = (action: FileChangeAction) => {
  const actionTextMap: Record<FileChangeAction, string> = {
    create: '新建',
    write: '写入',
    modify: '修改',
    delete: '删除',
  }
  return actionTextMap[action] || '更新'
}

const getLanguageByPath = (path: string) => {
  const ext = path.split('.').pop()?.toLowerCase()
  if (ext === 'vue') return 'vue'
  if (ext === 'ts') return 'typescript'
  if (ext === 'js' || ext === 'mjs' || ext === 'cjs') return 'javascript'
  if (ext === 'html') return 'html'
  if (ext === 'css' || ext === 'scss' || ext === 'less') return 'css'
  if (ext === 'json') return 'json'
  if (ext === 'md') return 'markdown'
  return 'text'
}

const ensureFileInTree = (path: string) => {
  if (!path) return
  const parts = path.split('/').filter(Boolean)
  let level = codeTree.value
  let currentPath = ''
  parts.forEach((part, index) => {
    currentPath = currentPath ? `${currentPath}/${part}` : part
    const isFile = index === parts.length - 1
    let node = level.find((item) => item.path === currentPath)
    if (!node) {
      node = {
        name: part,
        path: currentPath,
        directory: !isFile,
        previewable: isFile,
        language: isFile ? getLanguageByPath(part) : undefined,
        children: isFile ? undefined : [],
      }
      level.push(node)
    }
    if (!isFile) {
      node.children ||= []
      level = node.children
    }
  })
}

const handleFileChangedEvent = async (payload: WorkflowEventPayload, aiMessageIndex: number) => {
  const path = payload.payload?.path || payload.d
  if (!path) return
  const action = payload.payload?.action || 'write'
  if (action !== 'delete') {
    ensureFileInTree(path)
  }
  const fileName = path.split('/').pop() || path
  const messageItem = messages.value[aiMessageIndex]
  if (!messageItem?.reportItems?.some((item) => item.type === 'file' && item.path === path)) {
    appendReportItem(aiMessageIndex, {
      type: 'file',
      fileName,
      path,
      action,
    })
  }
  await reloadCodeTree(false)
  if (action === 'delete') {
    if (selectedFilePath.value === path) {
      selectedFilePath.value = ''
      selectedFileContent.value = ''
      selectedFileLanguage.value = 'text'
      selectedFileName.value = ''
      const first = findFirstPreviewableFile(codeTree.value)
      if (first?.path) {
        await selectCodeFile(first.path)
      }
    }
    return
  }
  await selectCodeFile(path)
}

const handleWorkflowEvent = async (eventName: string, payload: WorkflowEventPayload, aiMessageIndex: number) => {
  const content = payload.d || ''
  if (eventName === 'message_delta') {
    appendAiContent(aiMessageIndex, content)
    scrollToBottom()
    return
  } else if (eventName === 'file_changed') {
    activeWorkspaceTab.value = 'code'
    await handleFileChangedEvent(payload, aiMessageIndex)
  } else if (eventName === 'step') {
    activeWorkspaceTab.value = 'code'
    ensureReportIntro(aiMessageIndex)
    appendStepFromEvent(aiMessageIndex, payload)
  } else if (eventName === 'step_detail') {
    activeWorkspaceTab.value = 'code'
    appendStepDetailFromEvent(aiMessageIndex, payload)
  } else if (eventName === 'error') {
    appendReportItem(aiMessageIndex, {
      type: 'text',
      text: content.replace(/\s+/g, ' ').trim() || '生成过程中出现错误。',
    })
  } else if (eventName === 'done') {
    const messageItem = messages.value[aiMessageIndex]
    if (messageItem && !messageItem.content && !messageItem.reportItems?.length) {
      appendAiContent(aiMessageIndex, '本次没有检测到文件修改。')
    }
  } else {
    if (!content.trim()) return
    appendReportItem(aiMessageIndex, {
      type: 'text',
      text: content.replace(/\s+/g, ' ').trim(),
    })
  }
  scrollToBottom()
}

const generateCode = async (userMessage: string, aiMessageIndex: number) => {
  let streamCompleted = false
  try {
    const baseURL = request.defaults.baseURL || API_BASE_URL
    const params = new URLSearchParams({ appId: appId.value || '', message: userMessage })
    const url = `${baseURL}/app/chat?${params}`
    activeEventSource?.close()
    const eventSource = new EventSource(url, { withCredentials: true })
    activeEventSource = eventSource
    const completeStream = () => {
      if (streamCompleted) return
      streamCompleted = true
      isGenerating.value = false
      eventSource?.close()
      if (activeEventSource === eventSource) {
        activeEventSource = null
      }
      setTimeout(async () => {
        await getAppSummaryAfterGeneration()
        await loadGenerationStatus().catch((error) => {
          console.warn('刷新生成状态失败：', error)
        })
        updatePreview()
        await reloadCodeTree(false)
        activeWorkspaceTab.value = 'preview'
      }, 1000)
    }
    eventSource.addEventListener('message', async (event) => {
      if (streamCompleted) return
      try {
        const payload = JSON.parse(event.data) as WorkflowEventPayload
        await handleWorkflowEvent(payload.eventType || 'message_delta', payload, aiMessageIndex)
      } catch (error) {
        console.error('解析消息失败:', error)
        handleError(error, aiMessageIndex)
      }
    })
    const clientEvents = ['message_delta', 'step', 'step_detail', 'file_changed', 'error', 'done'] as const
    clientEvents.forEach((eventName) => {
      eventSource?.addEventListener(eventName, async (event) => {
        if (streamCompleted) return
        const payload = event.data ? (JSON.parse(event.data) as WorkflowEventPayload) : { eventType: eventName }
        await handleWorkflowEvent(eventName, payload, aiMessageIndex)
        if (eventName === 'done') {
          completeStream()
        }
      })
    })
    eventSource.onerror = function () {
      if (streamCompleted || !isGenerating.value) return
      handleError(new Error('SSE连接错误'), aiMessageIndex)
      eventSource?.close()
      if (activeEventSource === eventSource) {
        activeEventSource = null
      }
    }
  } catch (error) {
    console.error('创建 EventSource 失败：', error)
    handleError(error, aiMessageIndex)
  }
}

const getAppSummaryAfterGeneration = async () => {
  const id = route.params.id as string
  if (!id) return
  try {
    const res = await getAppVoById({ id: id as any })
    if (res.data.code === 0 && res.data.data) {
      appInfo.value = res.data.data
    }
  } catch (error) {
    console.warn('生成完成后刷新应用信息失败：', error)
  }
}

const handleError = (error: unknown, aiMessageIndex: number) => {
  console.error('生成代码失败：', error)
  replaceAiContent(aiMessageIndex, '抱歉，生成过程中出现了错误，请重试。')
  message.error('生成失败，请重试')
  isGenerating.value = false
}

const updatePreview = () => {
  if (appId.value) {
    const codeGenType = appInfo.value?.codeGenType || CodeGenTypeEnum.HTML
    previewUrl.value = getStaticPreviewUrl(codeGenType, appId.value)
    previewReady.value = true
  }
}

const scrollToBottom = () => {
  if (messagesContainer.value) {
    messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
  }
}

const getChatPanelMaxWidth = () => {
  const containerWidth = mainContentRef.value?.clientWidth || window.innerWidth
  return Math.min(CHAT_PANEL_MAX_WIDTH, Math.max(CHAT_PANEL_MIN_WIDTH, containerWidth - 420))
}

const clampChatPanelWidth = (width: number) => {
  const maxWidth = getChatPanelMaxWidth()
  return Math.min(Math.max(width, CHAT_PANEL_MIN_WIDTH), maxWidth)
}

const setChatPanelWidth = (width: number) => {
  chatPanelWidth.value = clampChatPanelWidth(width)
}

const getResizeClientX = (event: PointerEvent | MouseEvent) => event.clientX

const handleWorkspaceResizeMove = (event: PointerEvent | MouseEvent) => {
  if (!isResizingWorkspace.value) return
  setChatPanelWidth(resizeStartWidth + getResizeClientX(event) - resizeStartX)
}

const stopWorkspaceResize = () => {
  if (!isResizingWorkspace.value) return
  isResizingWorkspace.value = false
  document.body.classList.remove('is-resizing-workspace')
  window.removeEventListener('pointermove', handleWorkspaceResizeMove as EventListener)
  window.removeEventListener('pointerup', stopWorkspaceResize)
  window.removeEventListener('pointercancel', stopWorkspaceResize)
  window.removeEventListener('mousemove', handleWorkspaceResizeMove as EventListener)
  window.removeEventListener('mouseup', stopWorkspaceResize)
}

const beginWorkspaceResize = (clientX: number) => {
  if (window.innerWidth <= 1100) return
  resizeStartX = clientX
  resizeStartWidth = chatPanelWidth.value
  isResizingWorkspace.value = true
  document.body.classList.add('is-resizing-workspace')
  window.addEventListener('pointermove', handleWorkspaceResizeMove as EventListener)
  window.addEventListener('pointerup', stopWorkspaceResize)
  window.addEventListener('pointercancel', stopWorkspaceResize)
  window.addEventListener('mousemove', handleWorkspaceResizeMove as EventListener)
  window.addEventListener('mouseup', stopWorkspaceResize)
}

const startWorkspaceResize = (event: PointerEvent) => {
  event.preventDefault()
  beginWorkspaceResize(event.clientX)
}

const startWorkspaceMouseResize = (event: MouseEvent) => {
  event.preventDefault()
  beginWorkspaceResize(event.clientX)
}

const handleWorkspaceResizeKeydown = (event: KeyboardEvent) => {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  const step = event.shiftKey ? 48 : 16
  setChatPanelWidth(chatPanelWidth.value + (event.key === 'ArrowRight' ? step : -step))
}

const syncChatPanelWidth = () => {
  setChatPanelWidth(chatPanelWidth.value)
}

const reloadCodeTree = async (selectFirst = true) => {
  if (!appId.value || !canAccessCodeWorkspace.value) return
  loadingCodeTree.value = true
  try {
    const res = await listAppCodeTree({ appId: appId.value as any })
    if (res.data.code === 0 && res.data.data) {
      codeTree.value = res.data.data
      if (selectFirst && !selectedFilePath.value) {
        const first = findFirstPreviewableFile(codeTree.value)
        if (first?.path) {
          await selectCodeFile(first.path)
        }
      }
    }
  } catch (error) {
    console.error('加载代码树失败：', error)
    throw error
  } finally {
    loadingCodeTree.value = false
  }
}

const findFirstPreviewableFile = (nodes: CodeFileNode[]): CodeFileNode | null => {
  for (const node of nodes) {
    if (node.directory && node.children?.length) {
      const child = findFirstPreviewableFile(node.children)
      if (child) return child
    }
    if (!node.directory && node.previewable && node.path) {
      return node
    }
  }
  return null
}

const selectCodeFile = async (path: string) => {
  if (!appId.value || !path || !canAccessCodeWorkspace.value) return
  loadingCodeContent.value = true
  try {
    const res = await getAppCodeFileContent({ appId: appId.value as any, path })
    if (res.data.code === 0 && res.data.data) {
      selectedFilePath.value = res.data.data.path || path
      selectedFileContent.value = res.data.data.content || ''
      selectedFileLanguage.value = res.data.data.language || 'text'
      selectedFileName.value = res.data.data.name || path.split('/').pop() || path
      activeWorkspaceTab.value = 'code'
    } else {
      message.error(res.data.message || '读取文件失败')
    }
  } catch (error) {
    console.error('读取文件失败：', error)
    message.error('读取文件失败')
  } finally {
    loadingCodeContent.value = false
  }
}

const reloadCurrentFile = async () => {
  if (!selectedFilePath.value) return
  await selectCodeFile(selectedFilePath.value)
}

const downloadCode = async () => {
  if (!appId.value) {
    message.error('应用ID不存在')
    return
  }
  downloading.value = true
  try {
    const API_BASE_URL = request.defaults.baseURL || ''
    const url = `${API_BASE_URL}/app/download/${appId.value}`
    const response = await fetch(url, { method: 'GET', credentials: 'include' })
    if (!response.ok) throw new Error(`下载失败: ${response.status}`)
    const contentDisposition = response.headers.get('Content-Disposition')
    const fileName = contentDisposition?.match(/filename="(.+)"/)?.[1] || `app-${appId.value}.zip`
    const blob = await response.blob()
    const downloadUrl = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = downloadUrl
    link.download = fileName
    link.click()
    URL.revokeObjectURL(downloadUrl)
    message.success('代码下载成功')
  } catch (error) {
    console.error('下载失败：', error)
    message.error('下载失败，请重试')
  } finally {
    downloading.value = false
  }
}

const deployApp = async () => {
  if (!appId.value) {
    message.error('应用ID不存在')
    return
  }
  deploying.value = true
  try {
    const res = await deployAppApi({ appId: appId.value as any })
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

const openInNewTab = () => {
  if (previewUrl.value) window.open(previewUrl.value, '_blank')
}

const openDeployedSite = () => {
  if (deployUrl.value) window.open(deployUrl.value, '_blank')
}

const onIframeLoad = () => {
  previewReady.value = true
  const iframe = document.querySelector('.preview-iframe') as HTMLIFrameElement
  if (iframe) {
    visualEditor.init(iframe)
    visualEditor.onIframeLoad()
  }
}

const editApp = () => {
  if (appInfo.value?.id) {
    router.push(`/app/edit/${appInfo.value.id}`)
  }
}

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

const toggleEditMode = () => {
  const iframe = document.querySelector('.preview-iframe') as HTMLIFrameElement
  if (!iframe) {
    message.warning('请等待页面加载完成')
    return
  }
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

const handleAppNameUpdated = (event: Event) => {
  const detail = (event as CustomEvent<{ appId?: string; appName?: string }>).detail
  if (!detail?.appId || !detail.appName || String(detail.appId) !== String(appId.value)) {
    return
  }
  appInfo.value = {
    ...(appInfo.value || {}),
    id: appId.value,
    appName: detail.appName,
  }
}

onMounted(() => {
  fetchAppInfo()
  syncChatPanelWidth()
  window.addEventListener('resize', syncChatPanelWidth)
  window.addEventListener('app-name-updated', handleAppNameUpdated)
  window.addEventListener('message', (event) => {
    visualEditor.handleIframeMessage(event)
  })
})

watch(
  () => route.params.id,
  async (newId, oldId) => {
    if (!newId || newId === oldId) return
    resetPageState()
    await fetchAppInfo()
  },
)

onUnmounted(() => {
  activeEventSource?.close()
  activeEventSource = null
  stopWorkspaceResize()
  window.removeEventListener('resize', syncChatPanelWidth)
  window.removeEventListener('app-name-updated', handleAppNameUpdated)
})
</script>

<style scoped>
#appChatPage {
  height: 100vh;
  display: flex;
  flex-direction: column;
  padding: 10px 12px 12px 0;
  background:
    linear-gradient(180deg, rgba(255, 255, 255, 0.82) 0%, rgba(247, 247, 245, 0) 34%),
    var(--manus-bg);
  overflow: hidden;
}

.header-bar {
  height: 48px;
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 0 2px 10px 10px;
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
  gap: 7px;
  font-size: 16px;
  font-weight: 600;
  padding: 0;
}

.model-dot {
  width: 9px;
  height: 9px;
  border-radius: 999px;
  background: #111827;
  box-shadow: 0 0 0 4px rgba(17, 24, 39, 0.08);
}

.header-divider {
  width: 1px;
  height: 20px;
  background: rgba(120, 130, 150, 0.28);
}

.app-title-group {
  min-width: 0;
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.app-name {
  margin: 0;
  max-width: 340px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 16px;
  line-height: 1.2;
  font-weight: 650;
}

.code-gen-type-tag {
  flex: none;
  border: 1px solid #bfdbfe;
  border-radius: 999px;
  background: #eff6ff;
  color: #2563eb;
  padding: 2px 9px;
  font-size: 12px;
  line-height: 18px;
  font-weight: 600;
}

.main-content {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: minmax(330px, var(--chat-panel-width, 520px)) 10px minmax(480px, 1fr);
  gap: 0;
  padding: 0;
}

.chat-section,
.preview-section {
  min-height: 0;
  display: flex;
  flex-direction: column;
  border: 1px solid rgba(214, 214, 209, 0.88);
  border-radius: 18px;
  background: #ffffff;
  box-shadow: 0 18px 44px rgba(17, 24, 39, 0.08);
  overflow: hidden;
}

.chat-section {
  margin-right: 6px;
  background: rgba(255, 255, 255, 0.94);
}

.preview-section {
  margin-left: 6px;
  background: #f8fafc;
}

.workspace-resizer {
  position: relative;
  min-height: 0;
  cursor: col-resize;
  touch-action: none;
  border-radius: 999px;
  outline: none;
}

.workspace-resizer::before {
  content: '';
  position: absolute;
  inset: 8px 3px;
  border-radius: 999px;
  background: transparent;
  transition:
    background 160ms ease,
    box-shadow 160ms ease;
}

.workspace-resizer:hover::before,
.workspace-resizer:focus-visible::before,
.workspace-resizer--dragging::before {
  background: #cbd5e1;
  box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.12);
}

:global(body.is-resizing-workspace) {
  cursor: col-resize;
  user-select: none;
}

.messages-container {
  flex: 1;
  min-height: 0;
  overflow: auto;
  padding: 18px 18px 0;
  scrollbar-width: thin;
  scrollbar-color: #cbd5e1 transparent;
}

.message-item {
  margin-bottom: 18px;
}

.user-message,
.ai-message {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.user-message {
  justify-content: flex-end;
}

.message-avatar {
  flex: none;
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
}

.message-avatar :deep(.ant-avatar) {
  width: 36px;
  height: 36px;
  border: 1px solid rgba(15, 23, 42, 0.08);
  box-shadow: 0 8px 22px rgba(15, 23, 42, 0.1);
}

.message-content {
  max-width: min(94%, 680px);
  padding: 13px 15px;
  border-radius: 16px;
  background: #f8fafc;
  border: 1px solid #e5e7eb;
  color: #111827;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.04);
}

.ai-message .message-content--report {
  max-width: min(96%, 760px);
  padding: 14px 16px;
  border: 1px solid #eceff3;
  background: #ffffff;
  box-shadow: 0 10px 26px rgba(15, 23, 42, 0.05);
}

.user-message .message-content {
  background: #f3f7ff;
  border-color: #cfe0ff;
}

.generation-report {
  color: #111827;
  font-size: 14px;
  line-height: 1.72;
}

.report-stream-content {
  display: block;
  margin: 0 0 14px;
  color: #374151;
}

.report-stream-content :deep(.markdown-content) {
  color: inherit;
  line-height: inherit;
}

.report-stream-content :deep(.markdown-content > :first-child) {
  margin-top: 0;
}

.report-stream-content :deep(.markdown-content > :last-child) {
  margin-bottom: 0;
}

.report-intro,
.report-text {
  margin: 0 0 14px;
}

.report-step {
  margin: 14px 0 12px;
  padding-left: 12px;
  border-left: 2px solid #e5e7eb;
}

.report-step-title {
  color: #111827;
  font-weight: 500;
}

.report-step-summary {
  display: block;
  margin: 4px 0 0;
  color: #4b5563;
  font-size: 13px;
  line-height: 1.6;
}

.report-step-summary :deep(.markdown-content) {
  color: inherit;
  line-height: inherit;
}

.report-step-summary :deep(.markdown-content > :first-child) {
  margin-top: 0;
}

.report-step-summary :deep(.markdown-content > :last-child) {
  margin-bottom: 0;
}

.report-file {
  margin: 8px 0 12px 14px;
  display: flex;
  align-items: center;
  gap: 8px;
  color: #6b7280;
  font-size: 13px;
}

.report-file-icon {
  color: #9ca3af;
  font-size: 13px;
}

.report-file-action {
  flex: none;
  border-radius: 4px;
  background: #eff6ff;
  color: #2563eb;
  padding: 0 5px;
  font-size: 11px;
  line-height: 18px;
}

.report-file-name {
  color: #4b5563;
  font-weight: 500;
}

.report-file-path {
  color: #b5bac4;
  font-family: SFMono-Regular, Consolas, "Liberation Mono", Menlo, monospace;
}

.loading-indicator {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  margin-top: 6px;
  color: #64748b;
}

.selected-element-alert {
  margin: 0 16px 12px;
}

.input-container {
  padding: 0 18px 18px;
}

.input-wrapper {
  border: 1px solid #d7dce3;
  border-radius: 18px;
  background: #ffffff;
  padding: 12px;
  box-shadow: 0 18px 38px rgba(15, 23, 42, 0.11);
}

.input-wrapper :deep(.ant-input) {
  border: 0 !important;
  box-shadow: none !important;
  padding: 2px 2px 8px;
  resize: none;
  font-size: 14px;
  line-height: 1.65;
}

.input-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 10px;
  justify-content: space-between;
}

.input-actions :deep(.ant-btn) {
  height: 34px;
}

.input-actions :deep(.ant-btn-circle) {
  width: 34px;
}

.computer-chip {
  color: #334155;
  border-radius: 999px;
  background: #f8fafc;
  border-color: #e2e8f0;
}

.preview-header {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-bottom: 1px solid #e2e8f0;
  background: rgba(255, 255, 255, 0.94);
}

.preview-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.preview-actions :deep(.ant-btn) {
  height: 34px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border-radius: 10px;
  border-color: #e2e8f0;
}

.url-pill {
  min-width: 76px;
  justify-content: center;
}

.panel-tabs {
  display: flex;
  gap: 4px;
  padding: 3px;
  border: 1px solid #e5e7eb;
  border-radius: 999px;
  background: #f8fafc;
}

.panel-tab {
  border: 0;
  background: transparent;
  color: #475569;
  border-radius: 999px;
  padding: 7px 13px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  transition:
    background 160ms ease,
    color 160ms ease,
    box-shadow 160ms ease;
}

.panel-tab:disabled {
  cursor: not-allowed;
  color: #94a3b8;
  background: #f8fafc;
}

.panel-tab--active {
  background: #111827;
  color: #ffffff;
  box-shadow: 0 7px 18px rgba(17, 24, 39, 0.18);
}

.panel-tab--active:disabled {
  color: #ffffff;
  background: #111827;
  cursor: default;
}

.preview-content,
.code-workspace {
  flex: 1;
  min-height: 0;
}

.preview-content {
  position: relative;
  padding: 12px;
  background:
    linear-gradient(45deg, rgba(148, 163, 184, 0.12) 25%, transparent 25%),
    linear-gradient(-45deg, rgba(148, 163, 184, 0.12) 25%, transparent 25%),
    linear-gradient(45deg, transparent 75%, rgba(148, 163, 184, 0.12) 75%),
    linear-gradient(-45deg, transparent 75%, rgba(148, 163, 184, 0.12) 75%),
    #f8fafc;
  background-size: 22px 22px;
  background-position: 0 0, 0 11px, 11px -11px, -11px 0;
}

.preview-placeholder,
.preview-loading,
.code-loading {
  height: 100%;
  min-height: 0;
  display: grid;
  place-items: center;
  text-align: center;
  color: #64748b;
}

.preview-iframe {
  width: 100%;
  height: 100%;
  border: 0;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 18px 38px rgba(15, 23, 42, 0.12);
}

.code-workspace {
  display: grid;
  grid-template-columns: minmax(220px, 28%) minmax(260px, 1fr);
  min-height: 0;
  background: #f8fafc;
}

.code-tree {
  min-height: 0;
  border-right: 1px solid #e2e8f0;
  padding: 12px;
  overflow: auto;
  background: #ffffff;
}

.code-tree-header,
.code-editor-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-bottom: 12px;
}

.code-tree-title,
.code-editor-path {
  font-weight: 600;
  color: #0f172a;
}

.code-tree-empty {
  color: #64748b;
  font-size: 13px;
}

.code-tree-list {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.code-editor {
  min-height: 0;
  display: flex;
  flex-direction: column;
  padding: 12px;
}

.code-editor-body {
  flex: 1;
  min-height: 0;
  border: 1px solid #1e293b;
  border-radius: 12px;
  overflow: hidden;
  background: #0f172a;
}

.code-editor-meta {
  color: #64748b;
  font-size: 12px;
  margin-top: 4px;
}

.load-more-container {
  text-align: center;
  margin-bottom: 12px;
}

.empty-chat {
  min-height: 280px;
  display: grid;
  place-items: center;
  text-align: center;
  color: #64748b;
}

.empty-logo {
  margin-bottom: 12px;
}

@media (max-width: 1180px) {
  .main-content {
    grid-template-columns: minmax(320px, var(--chat-panel-width, 420px)) 10px minmax(360px, 1fr);
  }

  .app-name {
    max-width: 220px;
  }

  .code-workspace {
    grid-template-columns: 230px minmax(240px, 1fr);
  }
}

@media (max-width: 900px) {
  #appChatPage {
    height: calc(100vh - 64px);
    padding: 76px 12px 12px;
  }

  .header-bar {
    height: auto;
    align-items: flex-start;
    flex-direction: column;
    gap: 10px;
  }

  .header-left,
  .header-right {
    width: 100%;
  }

  .header-right {
    justify-content: flex-end;
  }

  .main-content {
    grid-template-columns: minmax(0, 1fr);
    grid-template-rows: minmax(360px, 42vh) minmax(420px, 1fr);
    gap: 12px;
  }

  .workspace-resizer {
    display: none;
  }

  .chat-section,
  .preview-section {
    margin: 0;
  }

  .code-workspace {
    grid-template-columns: 1fr;
  }

  .code-tree {
    max-height: 180px;
    border-right: 0;
    border-bottom: 1px solid #e2e8f0;
  }
}
</style>
