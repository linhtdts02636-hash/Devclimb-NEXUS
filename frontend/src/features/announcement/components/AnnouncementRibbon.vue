<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useAnnouncementStore } from '../announcementStore'
import AnnouncementTypeBadge from './AnnouncementTypeBadge.vue'

const ROTATE_INTERVAL = 5000
const REFRESH_INTERVAL = 5 * 60 * 1000

const announcementStore = useAnnouncementStore()
const currentIndex = ref(0)
const paused = ref(false)

let rotateTimer = null
let refreshTimer = null

const items = computed(() => announcementStore.ribbonItems)
const current = computed(() => items.value[currentIndex.value] ?? null)

function advance() {
  if (paused.value || items.value.length < 2 || document.hidden) return
  currentIndex.value = (currentIndex.value + 1) % items.value.length
}

watch(
  () => items.value.length,
  (length) => {
    if (currentIndex.value >= length) currentIndex.value = 0
  },
)

onMounted(() => {
  announcementStore.loadRibbon()
  rotateTimer = window.setInterval(advance, ROTATE_INTERVAL)
  // Tự làm mới để thông báo vừa hết hạn 7 ngày biến mất khỏi ribbon.
  refreshTimer = window.setInterval(() => announcementStore.refreshRibbon(), REFRESH_INTERVAL)
})

onBeforeUnmount(() => {
  window.clearInterval(rotateTimer)
  window.clearInterval(refreshTimer)
})
</script>

<template>
  <div
    v-if="current"
    class="ribbon-slot"
    @mouseenter="paused = true"
    @mouseleave="paused = false"
    @focusin="paused = true"
    @focusout="paused = false"
  >
    <RouterLink
      class="ribbon"
      :to="{ name: 'announcements', query: { announcement: String(current.id) } }"
      :aria-label="`${current.title}. Open announcement.`"
    >
      <AnnouncementTypeBadge :type="current.type" inverse />
      <Transition name="ribbon-fade" mode="out-in">
        <span :key="current.id" class="ribbon-title">{{ current.title }}</span>
      </Transition>
      <svg class="ribbon-arrow" viewBox="0 0 24 24" aria-hidden="true">
        <path d="M5 12h14M13 6l6 6-6 6" />
      </svg>
    </RouterLink>
  </div>
</template>

<style scoped>
.ribbon-slot {
  position: sticky;
  top: 68px;
  z-index: 39;
  display: flex;
  justify-content: center;
  padding: 8px var(--s-6) 0;
  /* Che nội dung trang khi ribbon đang dính, tránh chữ lộ qua khe 8px dưới navbar. */
  background: var(--bg);
  pointer-events: none;
}

.ribbon {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  width: 100%;
  max-width: calc(var(--rail) - var(--s-6) * 2);
  height: 38px;
  margin: 0 auto;
  padding: 0 14px;
  border-radius: var(--r-sm);
  background: var(--ac);
  color: var(--ac-ink);
  font: 500 13px / 1 var(--f-head);
  box-shadow: inset 0 -6px 12px var(--sh-in);
  pointer-events: auto;
  transition: filter 0.18s var(--ease);
}

.ribbon:hover {
  filter: brightness(1.06);
}

.ribbon-title {
  display: block;
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-align: center;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ribbon-arrow {
  width: 15px;
  height: 15px;
  flex: none;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.ribbon-fade-enter-active,
.ribbon-fade-leave-active {
  transition: opacity 0.18s var(--ease), transform 0.18s var(--ease);
}

.ribbon-fade-enter-from {
  opacity: 0;
  transform: translateY(3px);
}

.ribbon-fade-leave-to {
  opacity: 0;
  transform: translateY(-3px);
}

@media (max-width: 600px) {
  .ribbon-slot {
    padding: 6px var(--s-4) 0;
  }

  .ribbon {
    height: 36px;
    gap: var(--s-2);
    padding: 0 10px;
    font-size: 12px;
  }

  .ribbon-title {
    text-align: left;
  }
}
</style>
