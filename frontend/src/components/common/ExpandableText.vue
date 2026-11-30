<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps({
  text: { type: String, default: '' },
  maxHeight: { type: Number, default: 168 },
})

const contentEl = ref(null)
const expanded = ref(false)
const isOverflowing = ref(false)
const fullHeight = ref(0)
let resizeObserver = null

function measure() {
  const el = contentEl.value
  if (!el) return
  fullHeight.value = el.scrollHeight
  isOverflowing.value = el.scrollHeight > props.maxHeight + 4
}

watch(
  () => [props.text, props.maxHeight],
  async () => {
    expanded.value = false
    await nextTick()
    measure()
  },
)

onMounted(() => {
  measure()
  if (typeof ResizeObserver !== 'undefined' && contentEl.value) {
    resizeObserver = new ResizeObserver(measure)
    resizeObserver.observe(contentEl.value)
  }
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
})
</script>

<template>
  <div class="expandable-text">
    <div
      ref="contentEl"
      class="expandable-body"
      :class="{ 'is-faded': isOverflowing && !expanded }"
      :style="{
        maxHeight: expanded ? `${fullHeight}px` : `${maxHeight}px`,
      }"
    >
      <slot>{{ text }}</slot>
    </div>

    <button
      v-if="isOverflowing"
      type="button"
      class="toggle-btn"
      :class="{ 'is-expanded': expanded }"
      :aria-expanded="expanded"
      @click="expanded = !expanded"
    >
      <span>{{ expanded ? 'Show less' : 'Show more' }}</span>
      <svg class="toggle-ic" viewBox="0 0 24 24" aria-hidden="true">
        <path d="m6 9 6 6 6-6" />
      </svg>
    </button>
  </div>
</template>

<style scoped>
.expandable-text {
  min-width: 0;
}

.expandable-body {
  overflow: hidden;
  transition: max-height 0.25s var(--ease);
  overflow-wrap: anywhere;
  word-break: break-word;
}

.expandable-body.is-faded {
  -webkit-mask-image: linear-gradient(to bottom, #000 55%, transparent 100%);
  mask-image: linear-gradient(to bottom, #000 55%, transparent 100%);
}

.toggle-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 28px;
  margin-top: var(--s-2);
  padding: 0 12px;
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 999px;
  font: 500 var(--t-xs) / 1 var(--f-head);
  color: var(--tx);
  cursor: pointer;
  transition: background 0.15s var(--ease), transform 0.12s var(--ease);
}

.toggle-btn:hover {
  background: var(--s3);
}

.toggle-btn:active {
  transform: translateY(1px);
}

.toggle-ic {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.85;
  stroke-linecap: round;
  stroke-linejoin: round;
  transition: transform 0.2s var(--ease);
}

.toggle-btn.is-expanded .toggle-ic {
  transform: rotate(180deg);
}
</style>
