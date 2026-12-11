<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'

const props = defineProps({
  modelValue: { type: String, required: true },
  options: { type: Array, required: true },
  label: { type: String, required: true },
})
const emit = defineEmits(['update:modelValue'])

const isOpen = ref(false)
const activeIndex = ref(0)
const root = ref(null)
const listElement = ref(null)

const selected = computed(() => props.options.find((option) => option.value === props.modelValue) ?? props.options[0])

function open() {
  activeIndex.value = Math.max(0, props.options.findIndex((option) => option.value === props.modelValue))
  isOpen.value = true
  nextTick(() => listElement.value?.focus())
}

function close(returnFocus = true) {
  isOpen.value = false
  if (returnFocus) root.value?.querySelector('button')?.focus()
}

function choose(option) {
  emit('update:modelValue', option.value)
  close()
}

function handleListKeydown(event) {
  const count = props.options.length
  if (event.key === 'ArrowDown') activeIndex.value = (activeIndex.value + 1) % count
  else if (event.key === 'ArrowUp') activeIndex.value = (activeIndex.value - 1 + count) % count
  else if (event.key === 'Enter' || event.key === ' ') choose(props.options[activeIndex.value])
  else if (event.key === 'Escape') close()
  else if (event.key === 'Tab') {
    // Để Tab di chuyển focus bình thường, chỉ đóng danh sách.
    close(false)
    return
  } else return
  event.preventDefault()
}

function handleOutsideClick(event) {
  if (isOpen.value && !root.value?.contains(event.target)) close(false)
}

onMounted(() => document.addEventListener('mousedown', handleOutsideClick))
onBeforeUnmount(() => document.removeEventListener('mousedown', handleOutsideClick))
</script>

<template>
  <div ref="root" class="sort">
    <button type="button" class="trigger" aria-haspopup="listbox" :aria-expanded="isOpen" :aria-label="`${label}: ${selected.label}`" @click="isOpen ? close() : open()">
      {{ selected.label }}
      <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m6 9 6 6 6-6" /></svg>
    </button>
    <ul v-if="isOpen" ref="listElement" class="list" role="listbox" tabindex="-1" :aria-label="label" @keydown="handleListKeydown">
      <li
        v-for="(option, index) in options"
        :key="option.value"
        role="option"
        :aria-selected="option.value === modelValue"
        :class="{ active: index === activeIndex }"
        @mouseenter="activeIndex = index"
        @click="choose(option)"
      >
        {{ option.label }}
      </li>
    </ul>
  </div>
</template>

<style scoped>
.sort {
  position: relative;
}

.trigger {
  display: inline-flex;
  gap: var(--s-2);
  align-items: center;
  justify-content: space-between;
  height: 36px;
  padding: 0 var(--s-3);
  font-size: var(--t-sm);
  white-space: nowrap;
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  cursor: pointer;
  transition: border-color 0.15s var(--ease);
}

.trigger:hover,
.trigger[aria-expanded='true'] {
  border-color: var(--tx3);
}

.trigger:focus-visible {
  outline: none;
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.list {
  position: absolute;
  z-index: 20;
  top: calc(100% + 6px);
  right: 0;
  min-width: 100%;
  margin: 0;
  padding: var(--s-1);
  list-style: none;
  white-space: nowrap;
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: 0 12px 32px rgb(0 0 0 / 0.35);
}

.list:focus {
  outline: none;
}

.list li {
  padding: var(--s-2) var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
  border-radius: var(--r-sm);
  cursor: pointer;
}

.list li.active {
  color: var(--tx);
  background: var(--s3);
}

.list li[aria-selected='true'] {
  color: var(--ac);
}
</style>
