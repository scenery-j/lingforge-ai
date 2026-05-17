<template>
  <aside class="manus-sidebar" aria-label="主导航">
    <div class="sidebar-brand">
      <RouterLink to="/" class="brand-link">
        <img class="logo" src="@/assets/logo.png" alt="鱼 AI" />
        <span class="brand-title">鱼 AI</span>
      </RouterLink>
      <a-button class="collapse-btn" type="text" aria-label="收起侧边栏">
        <MenuFoldOutlined />
      </a-button>
    </div>

    <nav class="sidebar-nav">
      <button class="nav-item nav-item--primary" type="button" @click="goHome">
        <EditOutlined />
        <span>新建应用</span>
      </button>
      <button
        v-for="item in menuItems"
        :key="item.key"
        class="nav-item"
        :class="{ 'nav-item--active': selectedKeys.includes(item.key) }"
        type="button"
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
      <button
        v-for="app in sidebarApps"
        :key="app.id"
        class="task-item"
        :class="{ 'task-item--active': isCurrentApp(app.id) }"
        type="button"
        :title="app.appName || '未命名应用'"
        @click="goToApp(app.id)"
      >
        <AppstoreOutlined />
        <span>{{ app.appName || '未命名应用' }}</span>
      </button>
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
      <img class="logo" src="@/assets/logo.png" alt="鱼 AI" />
      <span class="brand-title">鱼 AI</span>
    </RouterLink>
    <a-button v-if="!loginUserStore.loginUser.id" type="primary" href="/user/login">登录</a-button>
  </header>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser.ts'
import { userLogout } from '@/api/userController.ts'
import { listMyAppVoByPage } from '@/api/appController.ts'
import {
  AppstoreOutlined,
  ClockCircleOutlined,
  EditOutlined,
  FilterOutlined,
  FolderAddOutlined,
  HomeOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  PlusOutlined,
  RobotOutlined,
  SearchOutlined,
  SettingOutlined,
} from '@ant-design/icons-vue'

const loginUserStore = useLoginUserStore()
const router = useRouter()
const route = useRoute()
const selectedKeys = ref<string[]>(['/'])
const sidebarApps = ref<API.AppVO[]>([])

router.afterEach((to) => {
  selectedKeys.value = [to.path]
})

selectedKeys.value = [route.path]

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

.logo {
  width: 26px;
  height: 26px;
  border-radius: 7px;
  object-fit: cover;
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
.task-item:hover,
.settings-trigger:hover {
  background: var(--manus-sidebar-hover);
}

.nav-item--primary,
.nav-item--active,
.task-item--active {
  background: var(--manus-sidebar-hover);
  font-weight: 600;
}

.nav-badge {
  margin-left: auto;
  border-radius: 999px;
  background: #e8f1ff;
  color: var(--manus-accent);
  padding: 0 6px;
  font-size: 11px;
}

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
