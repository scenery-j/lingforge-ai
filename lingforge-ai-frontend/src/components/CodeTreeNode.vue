<template>
  <div class="tree-node">
    <button
      v-if="node.directory"
      class="tree-node-row tree-node-row--folder"
      type="button"
      @click="expanded = !expanded"
    >
      <span class="tree-node-icon">{{ expanded ? '▾' : '▸' }}</span>
      <span class="tree-node-name">{{ node.name }}</span>
    </button>
    <button
      v-else
      class="tree-node-row tree-node-row--file"
      :class="{ 'tree-node-row--active': activePath === node.path }"
      type="button"
      @click="$emit('select', node.path || '')"
    >
      <span class="tree-node-icon">•</span>
      <span class="tree-node-name">{{ node.name }}</span>
      <span v-if="node.language" class="tree-node-lang">{{ node.language }}</span>
    </button>
    <div v-if="node.directory && expanded" class="tree-node-children">
      <CodeTreeNode
        v-for="child in node.children || []"
        :key="child.path"
        :node="child"
        :active-path="activePath"
        @select="$emit('select', $event)"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

defineOptions({ name: 'CodeTreeNode' })

defineProps<{
  node: API.CodeFileNodeVO
  activePath?: string
}>()

defineEmits<{
  (event: 'select', path: string): void
}>()

const expanded = ref(true)
</script>

<style scoped>
.tree-node {
  display: flex;
  flex-direction: column;
}

.tree-node-row {
  border: 0;
  background: transparent;
  color: #334155;
  width: 100%;
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 8px;
  text-align: left;
}

.tree-node-row--active {
  background: #e8f0ff;
  color: #1d4ed8;
}

.tree-node-row--folder {
  color: #0f172a;
}

.tree-node-icon {
  width: 14px;
  flex: none;
  color: #94a3b8;
}

.tree-node-lang {
  margin-left: auto;
  font-size: 11px;
  color: #94a3b8;
}

.tree-node-children {
  padding-left: 14px;
}
</style>
