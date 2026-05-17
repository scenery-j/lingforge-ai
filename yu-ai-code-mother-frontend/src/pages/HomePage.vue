<script setup lang="ts">
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser'
import { addApp, listGoodAppVoByPage, listMyAppVoByPage } from '@/api/appController'
import { getDeployUrl } from '@/config/env'
import AppCard from '@/components/AppCard.vue'
import {
  AppstoreAddOutlined,
  ArrowUpOutlined,
  CodeOutlined,
  DesktopOutlined,
  FileImageOutlined,
  GlobalOutlined,
  LayoutOutlined,
  PlusOutlined,
  ThunderboltOutlined,
} from '@ant-design/icons-vue'

const router = useRouter()
const loginUserStore = useLoginUserStore()

const userPrompt = ref('')
const creating = ref(false)

const myApps = ref<API.AppVO[]>([])
const myAppsPage = reactive({
  current: 1,
  pageSize: 6,
  total: 0,
})

const featuredApps = ref<API.AppVO[]>([])
const featuredAppsPage = reactive({
  current: 1,
  pageSize: 6,
  total: 0,
})

const promptPresets = [
  {
    label: '个人博客',
    icon: LayoutOutlined,
    prompt:
      '创建一个现代化的个人博客网站，包含文章列表、详情页、分类标签、搜索功能、评论系统和个人简介页面。采用简洁的设计风格，支持响应式布局，文章支持 Markdown 格式，首页展示最新文章和热门推荐。',
  },
  {
    label: '企业官网',
    icon: GlobalOutlined,
    prompt:
      '设计一个专业的企业官网，包含公司介绍、产品服务展示、新闻资讯、联系我们等页面。采用商务风格的设计，包含轮播图、产品展示卡片、团队介绍、客户案例展示，支持多语言切换和在线客服功能。',
  },
  {
    label: '在线商城',
    icon: AppstoreAddOutlined,
    prompt:
      '构建一个功能完整的在线商城，包含商品展示、购物车、用户注册登录、订单管理、支付结算等功能。设计现代化的商品卡片布局，支持商品搜索筛选、用户评价、优惠券系统和会员积分功能。',
  },
  {
    label: '作品集',
    icon: FileImageOutlined,
    prompt:
      '制作一个精美的作品展示网站，适合设计师、摄影师、艺术家等创作者。包含作品画廊、项目详情页、个人简历、联系方式等模块。采用网格布局展示作品，支持图片放大预览和作品分类筛选。',
  },
]

const setPrompt = (prompt: string) => {
  userPrompt.value = prompt
}

const createApp = async () => {
  if (!userPrompt.value.trim()) {
    message.warning('请输入应用描述')
    return
  }

  if (!loginUserStore.loginUser.id) {
    message.warning('请先登录')
    await router.push('/user/login')
    return
  }

  creating.value = true
  try {
    const res = await addApp({
      initPrompt: userPrompt.value.trim(),
    })

    if (res.data.code === 0 && res.data.data) {
      message.success('应用创建成功')
      await router.push(`/app/chat/${String(res.data.data)}`)
    } else {
      message.error('创建失败：' + res.data.message)
    }
  } catch (error) {
    console.error('创建应用失败：', error)
    message.error('创建失败，请重试')
  } finally {
    creating.value = false
  }
}

const loadMyApps = async () => {
  if (!loginUserStore.loginUser.id) {
    return
  }

  try {
    const res = await listMyAppVoByPage({
      pageNum: myAppsPage.current,
      pageSize: myAppsPage.pageSize,
      sortField: 'createTime',
      sortOrder: 'desc',
    })

    if (res.data.code === 0 && res.data.data) {
      myApps.value = res.data.data.records || []
      myAppsPage.total = res.data.data.totalRow || 0
    }
  } catch (error) {
    console.error('加载我的应用失败：', error)
  }
}

const loadFeaturedApps = async () => {
  try {
    const res = await listGoodAppVoByPage({
      pageNum: featuredAppsPage.current,
      pageSize: featuredAppsPage.pageSize,
      sortField: 'createTime',
      sortOrder: 'desc',
    })

    if (res.data.code === 0 && res.data.data) {
      featuredApps.value = res.data.data.records || []
      featuredAppsPage.total = res.data.data.totalRow || 0
    }
  } catch (error) {
    console.error('加载精选应用失败：', error)
  }
}

const viewChat = (appId: string | number | undefined) => {
  if (appId) {
    router.push(`/app/chat/${appId}?view=1`)
  }
}

const viewWork = (app: API.AppVO) => {
  if (app.deployKey) {
    window.open(getDeployUrl(app.deployKey), '_blank')
  }
}

onMounted(() => {
  loadMyApps()
  loadFeaturedApps()
})
</script>

<template>
  <main id="homePage">
    <div class="workspace-topbar">
      <button class="model-switch" type="button">
        鱼 AI Code Lite
        <span>⌄</span>
      </button>
      <div class="topbar-actions">
        <a-button shape="circle" aria-label="通知">
          <ThunderboltOutlined />
        </a-button>
        <a-button type="primary">开始生成</a-button>
      </div>
    </div>

    <section class="hero-panel" aria-labelledby="home-title">
      <div class="plan-pill">
        <span>免费计划</span>
        <a href="#my-apps">查看我的应用</a>
      </div>
      <h1 id="home-title">我能为你做什么？</h1>

      <div class="prompt-box">
        <a-textarea
          v-model:value="userPrompt"
          placeholder="分配一个任务或提问任何问题，例如：帮我创建一个摄影作品集网站"
          :rows="3"
          :maxlength="1000"
          class="prompt-input"
          @keydown.enter.prevent="createApp"
        />
        <div class="prompt-actions">
          <div class="prompt-tools">
            <a-button shape="circle" aria-label="添加">
              <PlusOutlined />
            </a-button>
            <a-button class="tool-chip">
              <DesktopOutlined />
              云电脑
              <span>新</span>
            </a-button>
          </div>
          <a-button
            class="send-button"
            type="primary"
            shape="circle"
            :loading="creating"
            :disabled="!userPrompt.trim()"
            aria-label="创建应用"
            @click="createApp"
          >
            <template #icon>
              <ArrowUpOutlined />
            </template>
          </a-button>
        </div>
      </div>

      <div class="quick-actions" aria-label="快捷创建">
        <button
          v-for="preset in promptPresets"
          :key="preset.label"
          class="quick-chip"
          type="button"
          @click="setPrompt(preset.prompt)"
        >
          <component :is="preset.icon" />
          <span>{{ preset.label }}</span>
        </button>
        <button class="quick-chip" type="button" @click="setPrompt('创建一个全栈后台管理系统，包含数据看板、表格管理、权限控制和响应式布局。')">
          <CodeOutlined />
          <span>开发管理系统</span>
        </button>
      </div>
    </section>

    <section id="my-apps" class="app-section">
      <div class="section-header">
        <div>
          <span>所有任务</span>
          <h2>我的作品</h2>
        </div>
        <a-pagination
          v-if="myAppsPage.total > myAppsPage.pageSize"
          v-model:current="myAppsPage.current"
          v-model:page-size="myAppsPage.pageSize"
          :total="myAppsPage.total"
          :show-size-changer="false"
          size="small"
          @change="loadMyApps"
        />
      </div>
      <a-empty v-if="loginUserStore.loginUser.id && myApps.length === 0" description="还没有生成过应用" />
      <a-empty v-else-if="!loginUserStore.loginUser.id" description="登录后查看你的应用" />
      <div v-else class="app-grid">
        <AppCard
          v-for="app in myApps"
          :key="app.id"
          :app="app"
          @view-chat="viewChat"
          @view-work="viewWork"
        />
      </div>
    </section>

    <section class="app-section">
      <div class="section-header">
        <div>
          <span>灵感库</span>
          <h2>精选案例</h2>
        </div>
        <a-pagination
          v-if="featuredAppsPage.total > featuredAppsPage.pageSize"
          v-model:current="featuredAppsPage.current"
          v-model:page-size="featuredAppsPage.pageSize"
          :total="featuredAppsPage.total"
          :show-size-changer="false"
          size="small"
          @change="loadFeaturedApps"
        />
      </div>
      <a-empty v-if="featuredApps.length === 0" description="暂无精选案例" />
      <div v-else class="app-grid">
        <AppCard
          v-for="app in featuredApps"
          :key="app.id"
          :app="app"
          :featured="true"
          @view-chat="viewChat"
          @view-work="viewWork"
        />
      </div>
    </section>
  </main>
</template>

<style scoped>
#homePage {
  height: 100vh;
  overflow: hidden;
  padding: 18px 32px 20px;
  background: var(--manus-bg);
  display: grid;
  grid-template-rows: 42px minmax(330px, 1fr) auto auto;
  row-gap: 14px;
}

.workspace-topbar {
  height: 42px;
  display: flex;
  align-items: center;
  justify-content: space-between;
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
}

.model-switch span {
  color: var(--manus-text-muted);
}

.topbar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.hero-panel {
  min-height: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 12px 0 6px;
}

.plan-pill {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  height: 34px;
  padding: 0 14px;
  border-radius: 999px;
  background: #efefed;
  color: var(--manus-text-muted);
  font-size: 13px;
  margin-bottom: 20px;
}

.plan-pill a {
  color: #1677ff;
  font-weight: 600;
}

.hero-panel h1 {
  margin: 0 0 22px;
  color: var(--manus-text);
  font-size: clamp(28px, 4vw, 40px);
  line-height: 1.2;
  font-weight: 600;
  letter-spacing: 0;
}

.prompt-box {
  width: min(760px, 100%);
  min-height: 112px;
  padding: 12px;
  border: 1px solid var(--manus-border-strong);
  border-radius: 18px;
  background: var(--manus-surface);
  box-shadow: var(--manus-shadow-md);
}

.prompt-input {
  border: 0 !important;
  padding: 4px 4px 10px;
  resize: none;
  color: var(--manus-text);
  font-size: 15px;
  box-shadow: none !important;
}

.prompt-input:focus {
  border: 0 !important;
  box-shadow: none !important;
}

.prompt-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.prompt-tools {
  display: flex;
  align-items: center;
  gap: 8px;
}

.tool-chip {
  height: 32px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.tool-chip span {
  color: var(--manus-accent);
  font-size: 12px;
}

.send-button {
  width: 36px;
  height: 36px;
}

.quick-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 18px;
}

.quick-chip {
  height: 36px;
  border: 1px solid var(--manus-border);
  border-radius: 999px;
  background: var(--manus-surface);
  color: var(--manus-text);
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 0 14px;
  font-weight: 500;
  transition:
    background 180ms ease,
    border-color 180ms ease,
    transform 180ms ease;
}

.quick-chip:hover {
  background: var(--manus-surface-soft);
  border-color: var(--manus-border-strong);
  transform: translateY(-1px);
}

.app-section {
  width: 100%;
  min-height: 0;
  margin: 0 auto;
  max-width: 1120px;
  overflow: hidden;
}

.section-header {
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 12px;
}

.section-header span {
  color: var(--manus-text-muted);
  font-size: 13px;
  font-weight: 600;
}

.section-header h2 {
  margin: 2px 0 0;
  color: var(--manus-text);
  font-size: 22px;
  line-height: 1.25;
}

.app-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 12px;
  max-height: 230px;
  overflow: hidden;
}

@media (max-width: 900px) {
  #homePage {
    height: calc(100vh - 64px);
    padding: 14px 16px 16px;
    grid-template-rows: minmax(320px, 1fr) auto auto;
  }

  .workspace-topbar {
    display: none;
  }

  .hero-panel {
    min-height: auto;
    padding-top: 12px;
  }

  .section-header {
    align-items: stretch;
    flex-direction: column;
  }

  .app-grid {
    max-height: 190px;
  }
}
</style>
