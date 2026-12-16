<script setup>
import { nextTick, onBeforeUnmount, ref } from 'vue'

// Menu ba chấm cho từng hàng bảng admin. Menu được Teleport ra body và đặt bằng position fixed
// vì .table-wrap có overflow-x: auto sẽ cắt mất dropdown nằm trong bảng.
defineProps({
  // [{ key, label, danger?, disabled? }]
  items: { type: Array, required: true },
  label: { type: String, default: 'Row actions' },
})

const emit = defineEmits(['select'])

const MENU_WIDTH = 168
const MENU_GAP = 6
const VIEWPORT_MARGIN = 8

const isOpen = ref(false)
const buttonElement = ref(null)
const menuElement = ref(null)
const position = ref({ top: 0, left: 0 })

function placeMenu() {
  const button = buttonElement.value
  if (!button) return
  const rect = button.getBoundingClientRect()
  const menuHeight = menuElement.value?.offsetHeight ?? 0
  const left = Math.min(Math.max(VIEWPORT_MARGIN, rect.right - MENU_WIDTH), window.innerWidth - MENU_WIDTH - VIEWPORT_MARGIN)
  // Hàng sát đáy màn hình thì mở lên trên để menu không bị cắt.
  const opensDown = rect.bottom + MENU_GAP + menuHeight <= window.innerHeight - VIEWPORT_MARGIN
  const top = opensDown ? rect.bottom + MENU_GAP : Math.max(VIEWPORT_MARGIN, rect.top - MENU_GAP - menuHeight)
  position.value = { top, left }
}

function closeOnOutsidePress(event) {
  if (buttonElement.value?.contains(event.target) || menuElement.value?.contains(event.target)) return
  close()
}

function closeOnEscape(event) {
  if (event.key !== 'Escape') return
  close()
  buttonElement.value?.focus()
}

function addListeners() {
  document.addEventListener('pointerdown', closeOnOutsidePress)
  document.addEventListener('keydown', closeOnEscape)
  window.addEventListener('resize', close)
  // Cuộn bất kỳ vùng nào (capture) cũng làm menu lệch khỏi nút nên đóng luôn.
  window.addEventListener('scroll', close, true)
}

function removeListeners() {
  document.removeEventListener('pointerdown', closeOnOutsidePress)
  document.removeEventListener('keydown', closeOnEscape)
  window.removeEventListener('resize', close)
  window.removeEventListener('scroll', close, true)
}

async function open() {
  isOpen.value = true
  addListeners()
  placeMenu()
  await nextTick()
  placeMenu()
}

function close() {
  if (!isOpen.value) return
  isOpen.value = false
  removeListeners()
}

function toggle() {
  if (isOpen.value) close()
  else open()
}

function choose(item) {
  if (item.disabled) return
  close()
  emit('select', item.key)
}

onBeforeUnmount(removeListeners)
</script>

<template>
  <button
    ref="buttonElement"
    class="kebab"
    type="button"
    aria-haspopup="menu"
    :aria-expanded="isOpen"
    :aria-label="label"
    data-test="row-menu-button"
    @click="toggle"
  >
    <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="5" cy="12" r="1.6" /><circle cx="12" cy="12" r="1.6" /><circle cx="19" cy="12" r="1.6" /></svg>
  </button>
  <Teleport to="body">
    <div
      v-if="isOpen"
      ref="menuElement"
      class="row-menu"
      role="menu"
      data-test="row-menu"
      :style="{ top: `${position.top}px`, left: `${position.left}px`, width: `${MENU_WIDTH}px` }"
    >
      <button
        v-for="item in items"
        :key="item.key"
        type="button"
        role="menuitem"
        :class="{ danger: item.danger }"
        :disabled="item.disabled"
        @click="choose(item)"
      >{{ item.label }}</button>
    </div>
  </Teleport>
</template>

<style scoped>
.kebab {
  display: inline-grid;
  place-items: center;
  width: 36px;
  height: 36px;
  color: var(--tx2);
  cursor: pointer;
  background: transparent;
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.kebab:hover,
.kebab[aria-expanded='true'] {
  color: var(--tx);
  background: var(--s2);
}

.kebab svg {
  width: 18px;
  height: 18px;
  fill: currentColor;
}

.row-menu {
  position: fixed;
  z-index: 1000;
  display: grid;
  padding: var(--s-1);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
}

.row-menu button {
  height: 36px;
  padding: 0 var(--s-3);
  font: inherit;
  font-size: var(--t-sm);
  color: var(--tx);
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: 0;
  border-radius: var(--r-sm);
}

.row-menu button:hover:not(:disabled) {
  background: var(--s2);
}

.row-menu button:disabled {
  color: var(--tx3, var(--tx2));
  cursor: not-allowed;
  opacity: 0.5;
}

.row-menu button.danger {
  color: var(--bad);
}
</style>
