<template>
  <div
    class="app-card"
    :class="{ 'app-card--featured': featured }"
    role="button"
    tabindex="0"
    :aria-label="`进入项目：${app.appName || '未命名应用'}`"
    @click="handleViewChat"
    @keydown.enter.prevent="handleViewChat"
    @keydown.space.prevent="handleViewChat"
  >
    <div class="app-preview">
      <img v-if="app.cover" :src="app.cover" :alt="app.appName" />
      <div v-else class="app-placeholder">
        <CodeOutlined />
      </div>
      <span v-if="featured" class="featured-badge">精选</span>
    </div>
    <div class="app-info">
      <a-avatar :src="app.user?.userAvatar" :size="30" class="app-avatar">
        {{ app.user?.userName?.charAt(0) || 'U' }}
      </a-avatar>
      <div class="app-meta">
        <h3 class="app-title">{{ app.appName || '未命名应用' }}</h3>
        <p class="app-author">
          {{ app.user?.userName || (featured ? '官方案例' : '未知用户') }}
        </p>
      </div>
      <div class="app-actions">
        <a-button size="small" type="primary" @click.stop="handleViewChat">对话</a-button>
        <a-button v-if="app.deployKey" size="small" @click.stop="handleViewWork">预览</a-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { CodeOutlined } from '@ant-design/icons-vue'

interface Props {
  app: API.AppVO
  featured?: boolean
}

interface Emits {
  (e: 'view-chat', appId: string | number | undefined): void
  (e: 'view-work', app: API.AppVO): void
}

const props = withDefaults(defineProps<Props>(), {
  featured: false,
})

const emit = defineEmits<Emits>()

const handleViewChat = () => {
  emit('view-chat', props.app.id)
}

const handleViewWork = () => {
  emit('view-work', props.app)
}
</script>

<style scoped>
.app-card {
  overflow: hidden;
  border: 1px solid var(--manus-border);
  border-radius: var(--manus-radius-lg);
  background: var(--manus-surface);
  box-shadow: var(--manus-shadow-sm);
  transition:
    border-color 180ms ease,
    box-shadow 180ms ease,
    transform 180ms ease;
  cursor: pointer;
}

.app-card:hover {
  border-color: var(--manus-border-strong);
  box-shadow: var(--manus-shadow-md);
  transform: translateY(-2px);
}

.app-card:focus-visible {
  outline: 3px solid rgba(17, 17, 17, 0.18);
  outline-offset: 3px;
}

.app-preview {
  position: relative;
  aspect-ratio: 16 / 10;
  overflow: hidden;
  background:
    linear-gradient(135deg, rgba(17, 17, 17, 0.08), rgba(17, 17, 17, 0.02)),
    var(--manus-surface-soft);
  display: flex;
  align-items: center;
  justify-content: center;
}

.app-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.app-placeholder {
  width: 52px;
  height: 52px;
  border-radius: 16px;
  display: grid;
  place-items: center;
  background: var(--manus-surface);
  color: var(--manus-text-muted);
  font-size: 24px;
  border: 1px solid var(--manus-border);
}

.featured-badge {
  position: absolute;
  top: 10px;
  left: 10px;
  border-radius: 999px;
  background: rgba(17, 17, 17, 0.82);
  color: #fff;
  padding: 4px 8px;
  font-size: 12px;
  font-weight: 600;
}

.app-info {
  min-height: 74px;
  padding: 12px;
  display: flex;
  align-items: center;
  gap: 10px;
}

.app-avatar {
  flex: none;
}

.app-meta {
  min-width: 0;
  flex: 1;
}

.app-title {
  margin: 0 0 2px;
  color: var(--manus-text);
  font-size: 15px;
  line-height: 1.35;
  font-weight: 650;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-author {
  margin: 0;
  color: var(--manus-text-muted);
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-actions {
  flex: none;
  display: flex;
  align-items: center;
  gap: 6px;
}

@media (max-width: 520px) {
  .app-info {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .app-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
