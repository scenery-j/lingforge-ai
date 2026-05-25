<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser'
import { addApp } from '@/api/appController'
import BrandMark from '@/components/BrandMark.vue'
import {
  AppstoreAddOutlined,
  ArrowUpOutlined,
  CodeOutlined,
  DesktopOutlined,
  FileImageOutlined,
  GlobalOutlined,
  LayoutOutlined,
  PlusOutlined,
} from '@ant-design/icons-vue'

const router = useRouter()
const loginUserStore = useLoginUserStore()

const userPrompt = ref('')
const creating = ref(false)

const capabilityCards = [
  {
    value: '01',
    title: '自然语言生成',
    desc: '描述页面、风格和业务流程，自动生成可运行的 Vue / HTML 应用。',
  },
  {
    value: '02',
    title: '可视化改稿',
    desc: '在预览中选中元素后按源码位置定位，减少 AI 猜文件带来的偏差。',
  },
  {
    value: '03',
    title: '代码与部署闭环',
    desc: '实时查看文件、下载源码、构建预览，并一键发布成可访问应用。',
  },
]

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

</script>

<template>
  <main id="homePage">
    <section class="landing-hero" aria-labelledby="home-title">
      <div class="hero-copy">
        <div class="brand-kicker">
          <BrandMark :size="32" />
          <span>灵构 AI 应用生成平台</span>
        </div>
        <h1 id="home-title">用一句话，把想法构造成可运行应用</h1>
        <p class="hero-subtitle">
          从需求理解、代码生成、可视化修改到部署预览，灵构 AI 帮你把产品原型和业务页面快速落地。
        </p>
        <div class="hero-metrics" aria-label="平台能力">
          <div v-for="item in capabilityCards" :key="item.title" class="metric-card">
            <span>{{ item.value }}</span>
            <strong>{{ item.title }}</strong>
            <p>{{ item.desc }}</p>
          </div>
        </div>
      </div>

      <div class="builder-panel" aria-label="创建应用">
        <div class="builder-header">
          <div>
            <span class="panel-eyebrow">Create Workspace</span>
            <h2>描述你要生成的应用</h2>
          </div>
          <span class="live-dot">实时生成</span>
        </div>

        <div class="prompt-box">
          <a-textarea
            v-model:value="userPrompt"
            placeholder="例如：生成一个科技感登录页，包含动态背景、账号密码登录、注册入口和响应式布局"
            :rows="5"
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
                云端预览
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

        <div class="preview-card" aria-hidden="true">
          <div class="preview-topline">
            <span></span>
            <span></span>
            <span></span>
          </div>
          <div class="preview-body">
            <div class="preview-sidebar">
              <i></i>
              <i></i>
              <i></i>
            </div>
            <div class="preview-screen">
              <div class="screen-bar"></div>
              <div class="screen-grid">
                <span></span>
                <span></span>
                <span></span>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  </main>
</template>

<style scoped>
#homePage {
  min-height: 100vh;
  overflow: auto;
  padding: 28px;
  background: #f4f6f8;
}

.landing-hero {
  min-height: calc(100vh - 56px);
  display: grid;
  grid-template-columns: minmax(360px, 0.92fr) minmax(420px, 1fr);
  align-items: center;
  gap: 34px;
  max-width: 1240px;
  margin: 0 auto;
}

.brand-kicker,
.live-dot,
.panel-eyebrow {
  display: inline-flex;
  align-items: center;
}

.brand-kicker {
  gap: 12px;
  color: #0f172a;
  font-weight: 700;
  margin-bottom: 24px;
}

.hero-copy h1 {
  max-width: 680px;
  margin: 0;
  color: #0f172a;
  font-size: clamp(42px, 5.8vw, 74px);
  line-height: 1.04;
  font-weight: 780;
  letter-spacing: 0;
}

.hero-subtitle {
  max-width: 620px;
  margin: 22px 0 0;
  color: #475569;
  font-size: 17px;
  line-height: 1.8;
}

.hero-metrics {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 34px;
}

.metric-card {
  min-height: 154px;
  padding: 16px;
  border: 1px solid #dfe3e8;
  border-radius: 16px;
  background: #ffffff;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.04);
}

.metric-card span {
  color: #0d9488;
  font-size: 12px;
  font-weight: 800;
}

.metric-card strong {
  display: block;
  margin: 12px 0 8px;
  color: #0f172a;
  font-size: 15px;
}

.metric-card p {
  margin: 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.65;
}

.builder-panel {
  position: relative;
  overflow: hidden;
  padding: 24px;
  border: 1px solid #dfe3e8;
  border-radius: 18px;
  background: #ffffff;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.06);
}

.builder-header,
.prompt-box,
.quick-actions,
.preview-card {
  position: relative;
  z-index: 1;
}

.builder-header {
  display: flex;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 18px;
}

.panel-eyebrow {
  color: #0d9488;
  font-size: 12px;
  font-weight: 800;
  text-transform: uppercase;
}

.builder-header h2 {
  margin: 4px 0 0;
  color: #0f172a;
  font-size: 24px;
}

.live-dot {
  height: 30px;
  padding: 0 11px;
  border-radius: 999px;
  background: #f0fdfa;
  color: #0f766e;
  font-size: 12px;
  font-weight: 700;
}

.prompt-box {
  padding: 14px;
  border: 1px solid #dfe3e8;
  border-radius: 18px;
  background: #f8fafc;
}

.prompt-input {
  border: 0 !important;
  padding: 4px 4px 12px;
  resize: none;
  color: #0f172a;
  font-size: 15px;
  line-height: 1.7;
  background: transparent;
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
  height: 34px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border-color: rgba(148, 163, 184, 0.38);
  border-radius: 999px;
  background: #ffffff;
}

.tool-chip span {
  color: #0d9488;
  font-size: 12px;
}

.send-button {
  width: 38px;
  height: 38px;
}

.quick-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 16px;
}

.quick-chip {
  height: 36px;
  border: 1px solid #dfe3e8;
  border-radius: 999px;
  background: #ffffff;
  color: #334155;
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
  background: #ffffff;
  border-color: #5eead4;
  transform: translateY(-1px);
}

.preview-card {
  margin-top: 22px;
  overflow: hidden;
  border: 1px solid #dfe3e8;
  border-radius: 14px;
  background: #f8fafc;
}

.preview-topline {
  height: 38px;
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 0 14px;
  border-bottom: 1px solid #e2e8f0;
}

.preview-topline span {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: #cbd5e1;
}

.preview-body {
  display: grid;
  grid-template-columns: 84px 1fr;
  gap: 16px;
  padding: 16px;
}

.preview-sidebar {
  display: grid;
  gap: 10px;
  align-content: start;
}

.preview-sidebar i,
.screen-bar,
.screen-grid span {
  border-radius: 999px;
  background: #e2e8f0;
}

.preview-sidebar i {
  height: 10px;
}

.preview-sidebar i:first-child {
  background: #0d9488;
}

.preview-screen {
  min-height: 164px;
  padding: 16px;
  border-radius: 16px;
  background: #f1f5f9;
}

.screen-bar {
  width: 60%;
  height: 14px;
  margin-bottom: 18px;
}

.screen-grid {
  display: grid;
  grid-template-columns: 1fr 0.75fr;
  gap: 12px;
}

.screen-grid span {
  height: 86px;
  border-radius: 14px;
}

.screen-grid span:first-child {
  background: #ccfbf1;
  border: 1px solid #99f6e4;
}

@media (max-width: 900px) {
  #homePage {
    min-height: calc(100vh - 64px);
    padding: 18px 16px;
  }

  .landing-hero {
    min-height: auto;
    grid-template-columns: 1fr;
  }

  .hero-metrics {
    grid-template-columns: 1fr;
  }

  .builder-panel {
    padding: 18px;
  }
}
</style>
