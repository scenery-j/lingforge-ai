<template>
  <a-layout
    class="basic-layout"
    :class="{
      'basic-layout--auth': isAuthPage,
      'basic-layout--sidebar-collapsed': sidebarCollapsed,
    }"
  >
    <GlobalHeader v-model:collapsed="sidebarCollapsed" />
    <a-layout-content class="main-content">
      <router-view />
    </a-layout-content>
  </a-layout>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import GlobalHeader from '@/components/GlobalHeader.vue'

const route = useRoute()
const isAuthPage = computed(() => route.path.startsWith('/user/'))
const sidebarCollapsed = ref(false)

watch(isAuthPage, (authPage) => {
  if (authPage) {
    sidebarCollapsed.value = false
  }
})
</script>

<style scoped>
.basic-layout {
  min-height: 100vh;
  background: var(--manus-bg);
  padding-left: var(--manus-sidebar-width);
  transition: padding-left 180ms ease;
}

.basic-layout--sidebar-collapsed {
  padding-left: var(--manus-sidebar-collapsed-width);
}

.main-content {
  width: 100%;
  padding: 0;
  background: var(--manus-bg);
  margin: 0;
  min-height: 100vh;
}

.basic-layout--auth {
  padding-left: 0;
}

.basic-layout--auth :deep(.manus-sidebar) {
  display: none;
}

@media (max-width: 900px) {
  .basic-layout {
    padding-left: 0;
    padding-top: 64px;
  }
}
</style>
