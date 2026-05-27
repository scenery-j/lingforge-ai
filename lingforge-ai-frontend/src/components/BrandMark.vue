<template>
  <span
    class="brand-mark"
    :class="`brand-mark--${variant}`"
    :style="markStyle"
    aria-hidden="true"
  >
    <svg viewBox="0 0 64 64" role="img" focusable="false">
      <rect
        class="brand-mark__shell"
        x="4"
        y="4"
        width="56"
        height="56"
        rx="16"
      />
      <template v-if="variant === 'user'">
        <circle class="brand-mark__avatar-ring" cx="32" cy="26" r="7" />
        <path class="brand-mark__avatar-line" d="M20 45c2.7-7.1 6.7-10.6 12-10.6S41.3 37.9 44 45" />
        <path class="brand-mark__signal" d="M46 17h-8" />
        <circle class="brand-mark__node" cx="48" cy="17" r="3.2" />
      </template>
      <template v-else>
        <path class="brand-mark__glyph" d="M22 18v27h22" />
        <path class="brand-mark__cut" d="M30 18h17v17" />
        <path class="brand-mark__signal" d="M43 21l-9 9" />
        <circle class="brand-mark__node" cx="48" cy="17" r="3.4" />
      </template>
    </svg>
  </span>
</template>

<script setup lang="ts">
import { computed } from 'vue'

type BrandMarkVariant = 'logo' | 'ai' | 'user'

const props = withDefaults(defineProps<{
  variant?: BrandMarkVariant
  size?: number
}>(), {
  variant: 'logo',
  size: 28,
})

const markStyle = computed(() => ({
  width: `${props.size}px`,
  height: `${props.size}px`,
}))
</script>

<style scoped>
.brand-mark {
  flex: none;
  display: inline-grid;
  place-items: center;
  border-radius: 28%;
  color: #ffffff;
}

.brand-mark svg {
  width: 100%;
  height: 100%;
  display: block;
}

.brand-mark__shell {
  fill: #0f172a;
  stroke: rgba(34, 211, 238, 0.72);
  stroke-width: 1.5;
}

.brand-mark__glyph,
.brand-mark__cut,
.brand-mark__signal,
.brand-mark__avatar-ring,
.brand-mark__avatar-line {
  fill: none;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.brand-mark__glyph {
  stroke: #ffffff;
  stroke-width: 7;
}

.brand-mark__cut {
  stroke: rgba(255, 255, 255, 0.46);
  stroke-width: 4;
}

.brand-mark__signal {
  stroke: #22d3ee;
  stroke-width: 3.5;
}

.brand-mark__node {
  fill: #22d3ee;
}

.brand-mark__avatar-ring,
.brand-mark__avatar-line {
  stroke: #ffffff;
  stroke-width: 5;
}

.brand-mark--ai .brand-mark__shell {
  fill: #111827;
  stroke: rgba(96, 165, 250, 0.7);
}

.brand-mark--ai .brand-mark__node,
.brand-mark--ai .brand-mark__signal {
  stroke: #60a5fa;
  fill: #60a5fa;
}

.brand-mark--user .brand-mark__shell {
  fill: #182033;
  stroke: rgba(148, 163, 184, 0.72);
}

.brand-mark--user .brand-mark__node,
.brand-mark--user .brand-mark__signal {
  stroke: #94a3b8;
  fill: #94a3b8;
}
</style>
