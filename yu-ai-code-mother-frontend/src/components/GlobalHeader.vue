<template>
  <aside class="manus-sidebar" :class="{ 'manus-sidebar--collapsed': props.collapsed }" aria-label="主导航">
    <div class="sidebar-brand">
      <RouterLink to="/" class="brand-link" :title="props.collapsed ? '灵构 AI' : undefined">
        <BrandMark :size="28" />
        <span class="brand-title">灵构 AI</span>
      </RouterLink>
      <a-button
        class="collapse-btn"
        type="text"
        :aria-label="props.collapsed ? '展开侧边栏' : '收起侧边栏'"
        :title="props.collapsed ? '展开侧边栏' : '收起侧边栏'"
        @click="toggleSidebar"
      >
        <MenuUnfoldOutlined v-if="props.collapsed" />
        <MenuFoldOutlined v-else />
      </a-button>
    </div>

    <nav class="sidebar-nav">
      <button class="nav-item nav-item--primary" type="button" title="新建应用" @click="goHome">
        <EditOutlined />
        <span>新建应用</span>
      </button>
      <button
        v-for="item in menuItems"
        :key="item.key"
        class="nav-item"
        :class="{ 'nav-item--active': selectedKeys.includes(item.key) }"
        type="button"
        :title="item.label"
        @click="handleNavClick(item.key)"
      >
        <component :is="item.icon" />
        <span>{{ item.label }}</span>
        <span v-if="item.badge" class="nav-badge">{{ item.badge }}</span>
      </button>
    </nav>

    <div class="sidebar-section">
      <div class="section-title">
        <span>项目</span>
        <a-button type="text" size="small" aria-label="新建项目">
          <PlusOutlined />
        </a-button>
      </div>
      <button class="nav-item" type="button" @click="goHome">
        <FolderAddOutlined />
        <span>新项目</span>
      </button>
    </div>

    <div class="sidebar-section sidebar-section--tasks">
      <div class="section-title">
        <span>所有应用</span>
        <FilterOutlined />
      </div>
      <div
        v-for="app in sidebarApps"
        :key="app.id"
        class="task-item-wrap"
        :class="{ 'task-item-wrap--active': isCurrentApp(app.id) }"
      >
        <button
          class="task-item"
          type="button"
          :title="app.appName || '未命名应用'"
          @click="goToApp(app.id)"
        >
          <AppstoreOutlined />
          <span class="task-name">{{ app.appName || '未命名应用' }}</span>
        </button>
        <button
          class="task-action-btn task-edit-btn"
          type="button"
          aria-label="修改应用名称"
          title="修改应用名称"
          @click.stop="openRenameModal(app)"
        >
          <EditOutlined />
        </button>
        <a-popconfirm
          title="确定删除这个应用吗？"
          ok-text="删除"
          cancel-text="取消"
          placement="right"
          @confirm="deleteSidebarApp(app.id)"
        >
          <button
            class="task-action-btn task-delete-btn"
            type="button"
            aria-label="删除应用"
            title="删除应用"
            @click.stop
          >
            <DeleteOutlined />
          </button>
        </a-popconfirm>
      </div>
      <div v-if="loginUserStore.loginUser.id && sidebarApps.length === 0" class="task-empty">
        暂无作品
      </div>
      <button v-if="!loginUserStore.loginUser.id" class="task-item" type="button" @click="router.push('/user/login')">
        <AppstoreOutlined />
        <span>登录查看作品</span>
      </button>
    </div>

    <div class="sidebar-footer">
      <a-dropdown v-if="loginUserStore.loginUser.id" placement="topLeft">
        <button class="settings-trigger" type="button">
          <SettingOutlined />
          <span>设置</span>
        </button>
        <template #overlay>
          <a-menu>
            <a-menu-item disabled>
              {{ loginUserStore.loginUser.userName ?? '无名' }}
            </a-menu-item>
            <a-menu-divider />
            <a-menu-item @click="doLogout">
              <LogoutOutlined />
              退出登录
            </a-menu-item>
          </a-menu>
        </template>
      </a-dropdown>
      <button v-else class="settings-trigger" type="button" @click="router.push('/user/login')">
        <SettingOutlined />
        <span>设置</span>
      </button>
    </div>
  </aside>

  <header class="mobile-header">
    <RouterLink to="/" class="brand-link">
      <BrandMark :size="28" />
      <span class="brand-title">灵构 AI</span>
    </RouterLink>
    <a-button v-if="!loginUserStore.loginUser.id" type="primary" href="/user/login">登录</a-button>
  </header>

  <a-modal
    v-model:open="renameModalOpen"
    title="修改应用名称"
    ok-text="保存"
    cancel-text="取消"
    :confirm-loading="renameSubmitting"
    @ok="submitRenameApp"
    @cancel="closeRenameModal"
  >
    <a-input
      v-model:value="renameInput"
      placeholder="请输入新的应用名称"
      :maxlength="40"
      show-count
      @press-enter="submitRenameApp"
    />
  </a-modal>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser.ts'
import { userLogout } from '@/api/userController.ts'
import { deleteApp, listMyAppVoByPage, updateApp } from '@/api/appController.ts'
import BrandMark from '@/components/BrandMark.vue'
import {
  AppstoreOutlined,
  ClockCircleOutlined,
  DeleteOutlined,
  EditOutlined,
  FilterOutlined,
  FolderAddOutlined,
  HomeOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuUnfoldOutlined,
  PlusOutlined,
  RobotOutlined,
  SearchOutlined,
  SettingOutlined,
} from '@ant-design/icons-vue'

const props = withDefaults(defineProps<{
  collapsed?: boolean
}>(), {
  collapsed: false,
})

const emit = defineEmits<{
  'update:collapsed': [value: boolean]
}>()

const loginUserStore = useLoginUserStore()
const router = useRouter()
const route = useRoute()
const selectedKeys = ref<string[]>(['/'])
const sidebarApps = ref<API.AppVO[]>([])
const renameModalOpen = ref(false)
const renameSubmitting = ref(false)
const renamingApp = ref<API.AppVO>()
const renameInput = ref('')

router.afterEach((to) => {
  selectedKeys.value = [to.path]
})

selectedKeys.value = [route.path]

const toggleSidebar = () => {
  emit('update:collapsed', !props.collapsed)
}

const originItems = computed(() => [
  {
    key: '/',
    icon: HomeOutlined,
    label: '主页',
  },
  {
    key: '/agent',
    icon: RobotOutlined,
    label: 'Agent',
  },
  {
    key: '/schedule',
    icon: ClockCircleOutlined,
    label: '定时任务',
    badge: '新',
  },
  {
    key: '/search',
    icon: SearchOutlined,
    label: '搜索',
  },
  {
    key: '/admin/userManage',
    icon: SettingOutlined,
    label: '用户管理',
  },
  {
    key: '/admin/appManage',
    icon: AppstoreOutlined,
    label: '应用管理',
  },
])

const menuItems = computed(() =>
  originItems.value.filter((menu) => {
    if (menu.key.startsWith('/admin')) {
      return loginUserStore.loginUser?.userRole === 'admin'
    }
    return true
  }),
)

const goHome = () => {
  router.push('/')
}

const loadSidebarApps = async () => {
  if (!loginUserStore.loginUser.id) {
    sidebarApps.value = []
    return
  }

  try {
    const res = await listMyAppVoByPage({
      pageNum: 1,
      pageSize: 8,
      sortField: 'createTime',
      sortOrder: 'desc',
    })
    if (res.data.code === 0 && res.data.data) {
      sidebarApps.value = res.data.data.records || []
    }
  } catch (error) {
    console.error('加载侧边栏作品失败：', error)
  }
}

const goToApp = (appId: string | number | undefined) => {
  if (appId) {
    router.push(`/app/chat/${appId}?view=1`)
  }
}

const isCurrentApp = (appId: string | number | undefined) => {
  return appId && route.path === `/app/chat/${appId}`
}

const openRenameModal = (app: API.AppVO) => {
  renamingApp.value = app
  renameInput.value = app.appName || ''
  renameModalOpen.value = true
}

const closeRenameModal = () => {
  if (renameSubmitting.value) return
  renameModalOpen.value = false
  renamingApp.value = undefined
  renameInput.value = ''
}

const submitRenameApp = async () => {
  const app = renamingApp.value
  if (!app?.id) return
  const appName = renameInput.value.trim()
  if (!appName) {
    message.warning('应用名称不能为空')
    return
  }
  if (appName === (app.appName || '')) {
    closeRenameModal()
    return
  }
  renameSubmitting.value = true
  try {
    const res = await updateApp({
      id: app.id,
      appName,
    })
    if (res.data.code === 0) {
      sidebarApps.value = sidebarApps.value.map((item) =>
        String(item.id) === String(app.id) ? { ...item, appName } : item,
      )
      window.dispatchEvent(new CustomEvent('app-name-updated', {
        detail: {
          appId: String(app.id),
          appName,
        },
      }))
      message.success('应用名称已更新')
      renameModalOpen.value = false
      renamingApp.value = undefined
      renameInput.value = ''
      return
    }
    message.error('修改失败：' + res.data.message)
  } catch (error) {
    console.error('修改应用名称失败：', error)
    message.error('修改失败，请重试')
  } finally {
    renameSubmitting.value = false
  }
}

const deleteSidebarApp = async (appId: string | number | undefined) => {
  if (!appId) {
    return
  }
  try {
    const res = await deleteApp({ id: appId as number })
    if (res.data.code === 0) {
      message.success('删除成功')
      sidebarApps.value = sidebarApps.value.filter((app) => app.id !== appId)
      if (isCurrentApp(appId)) {
        await router.push('/')
      }
      return
    }
    message.error('删除失败：' + res.data.message)
  } catch (error) {
    console.error('删除侧边栏应用失败：', error)
    message.error('删除失败，请重试')
  }
}

const handleNavClick = (key: string) => {
  selectedKeys.value = [key]
  const availableRoutes = ['/', '/admin/userManage', '/admin/appManage']
  if (availableRoutes.includes(key)) {
    router.push(key)
  } else {
    message.info('该模块正在规划中')
  }
}

const doLogout = async () => {
  const res = await userLogout()
  if (res.data.code === 0) {
    loginUserStore.setLoginUser({
      userName: '未登录',
    })
    sidebarApps.value = []
    message.success('退出登录成功')
    await router.push('/user/login')
  } else {
    message.error('退出登录失败，' + res.data.message)
  }
}

onMounted(loadSidebarApps)

watch(
  () => loginUserStore.loginUser.id,
  () => {
    loadSidebarApps()
  },
)
</script>

<style scoped>
.manus-sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 50;
  width: var(--manus-sidebar-width);
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: var(--manus-sidebar);
  border-right: 1px solid var(--manus-border);
  padding: 12px 8px;
  transition:
    width 180ms ease,
    padding 180ms ease;
}

.manus-sidebar--collapsed {
  width: var(--manus-sidebar-collapsed-width);
  padding: 12px 8px;
}

.manus-sidebar--collapsed .sidebar-brand {
  justify-content: center;
  padding: 0;
}

.manus-sidebar--collapsed .brand-link {
  display: none;
}

.manus-sidebar--collapsed .nav-item,
.manus-sidebar--collapsed .task-item {
  width: 40px;
  height: 40px;
  min-height: 40px;
  justify-content: center;
  padding: 0;
}

.manus-sidebar--collapsed .sidebar-nav,
.manus-sidebar--collapsed .sidebar-section,
.manus-sidebar--collapsed .sidebar-footer {
  display: none;
}

.manus-sidebar--collapsed .nav-item span,
.manus-sidebar--collapsed .nav-badge,
.manus-sidebar--collapsed .task-item span {
  display: none;
}

.sidebar-brand,
.mobile-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.sidebar-brand {
  height: 38px;
  margin-bottom: 12px;
  padding: 0 4px;
}

.brand-link {
  min-width: 0;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 650;
  color: var(--manus-text);
}

.brand-title {
  font-size: 17px;
  line-height: 1;
}

.collapse-btn {
  width: 32px;
  height: 32px;
  color: var(--manus-text-muted);
}

.sidebar-nav,
.sidebar-section {
  display: grid;
  gap: 4px;
  align-content: start;
}

.sidebar-section {
  margin-top: 20px;
}

.sidebar-section--tasks {
  min-height: 0;
  flex: 1;
  overflow: hidden;
}

.section-title {
  height: 30px;
  padding: 0 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: var(--manus-text-muted);
  font-size: 12px;
  font-weight: 600;
}

.nav-item,
.task-item,
.task-item-wrap,
.settings-trigger {
  width: 100%;
  min-height: 36px;
  border: 0;
  border-radius: var(--manus-radius-sm);
  display: flex;
  align-items: center;
  gap: 10px;
  background: transparent;
  color: var(--manus-text);
  text-align: left;
  transition:
    background 180ms ease,
    color 180ms ease;
}

.nav-item,
.task-item {
  padding: 8px 10px;
  font-size: 14px;
}

.nav-item:hover,
.task-item-wrap:hover,
.settings-trigger:hover {
  background: var(--manus-sidebar-hover);
}

.nav-item--primary,
.nav-item--active,
.task-item-wrap--active {
  background: var(--manus-sidebar-hover);
  font-weight: 600;
}

.task-item-wrap {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 28px 28px;
  gap: 2px;
  padding: 0 2px 0 0;
}

.task-item-wrap .task-item {
  min-width: 0;
  width: auto;
}

.task-item-wrap .task-item:hover {
  background: transparent;
}

.task-action-btn {
  width: 26px;
  height: 28px;
  flex: none;
  justify-self: center;
  border: 0;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  background: transparent;
  color: var(--manus-text-subtle);
  cursor: pointer;
  opacity: 0.62;
  transition:
    opacity 160ms ease,
    background 160ms ease,
    color 160ms ease;
}

.task-edit-btn {
  opacity: 0;
}

.task-item-wrap:hover .task-action-btn,
.task-action-btn:focus-visible {
  opacity: 1;
}

.task-edit-btn:hover {
  background: #e8f1ff;
  color: var(--manus-accent);
}

.task-delete-btn:hover {
  background: #ffe8e8;
  color: #c2413d;
}

.nav-badge {
  margin-left: auto;
  border-radius: 999px;
  background: #e8f1ff;
  color: var(--manus-accent);
  padding: 0 6px;
  font-size: 11px;
}

.task-name,
.task-item span {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.task-empty {
  padding: 8px 10px;
  color: var(--manus-text-subtle);
  font-size: 13px;
}

.sidebar-footer {
  display: grid;
  padding-top: 12px;
}

.settings-trigger {
  padding: 8px 10px;
  font-weight: 500;
  font-size: 14px;
}

.settings-trigger span {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mobile-header {
  display: none;
  position: fixed;
  inset: 0 0 auto;
  z-index: 60;
  height: 64px;
  padding: 0 16px;
  background: rgba(247, 247, 245, 0.92);
  border-bottom: 1px solid var(--manus-border);
  backdrop-filter: blur(18px);
}

@media (max-width: 900px) {
  .manus-sidebar {
    display: none;
  }

  .mobile-header {
    display: flex;
  }
}
</style>
