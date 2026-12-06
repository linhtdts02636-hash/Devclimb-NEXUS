<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useTemplateRef, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useNotificationStore } from '../notificationStore'
import { destinationOf } from '../notificationDisplay'
import NotificationList from './NotificationList.vue'

const notificationStore = useNotificationStore()
const router = useRouter()
const isOpen = ref(false)
const isRinging = ref(false)
const wrapper = useTemplateRef('wrapper')

const badgeLabel = computed(() => (notificationStore.unreadCount > 99 ? '99+' : String(notificationStore.unreadCount)))

// Rung chuông khi bấm và khi có thông báo mới đến; bỏ cờ sau khi chạy xong để lần sau chạy lại được.
function ring() {
  isRinging.value = false
  requestAnimationFrame(() => {
    isRinging.value = true
  })
}

function toggle() {
  isOpen.value = !isOpen.value
  ring()
}

watch(
  () => notificationStore.unreadCount,
  (count, previous) => {
    if (count > previous) ring()
  },
)

function close() {
  isOpen.value = false
}

async function openNotification(notification) {
  notificationStore.markRead(notification)
  const destination = destinationOf(notification)
  close()
  if (destination) await router.push(destination)
}

// composedPath còn đúng dù phần tử vừa bấm đã bị Vue thay khi danh sách vẽ lại.
function closeOnOutsideClick(event) {
  if (isOpen.value && !event.composedPath().includes(wrapper.value)) close()
}

function closeOnEscape(event) {
  if (event.key === 'Escape') close()
}

onMounted(() => {
  notificationStore.connect()
  document.addEventListener('click', closeOnOutsideClick)
  document.addEventListener('keydown', closeOnEscape)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', closeOnOutsideClick)
  document.removeEventListener('keydown', closeOnEscape)
})
</script>

<template>
  <div ref="wrapper" class="bell-wrap">
    <button
      type="button"
      class="bell"
      aria-label="Notifications"
      aria-haspopup="dialog"
      :aria-expanded="isOpen"
      @click="toggle"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true" :class="{ ringing: isRinging }" @animationend="isRinging = false">
        <path d="M6 9a6 6 0 1 1 12 0c0 6 2.5 7.5 2.5 7.5h-17S6 15 6 9z" />
        <path d="M10 20a2 2 0 0 0 4 0" />
      </svg>
      <span v-if="notificationStore.unreadCount > 0" class="unread-badge" :aria-label="`${notificationStore.unreadCount} unread`">
        {{ badgeLabel }}
      </span>
    </button>

    <div v-if="isOpen" class="panel" role="dialog" aria-label="Notifications">
      <NotificationList @open="openNotification">
        <template #title><h2>Notifications</h2></template>
      </NotificationList>
      <div class="foot">
        <RouterLink to="/notifications" @click="close">See all notifications</RouterLink>
      </div>
    </div>
  </div>
</template>

<style scoped>
.bell-wrap {
  position: relative;
}

.bell {
  position: relative;
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: var(--r-sm);
  color: var(--tx2);
  transition: background 0.2s var(--ease), color 0.2s var(--ease);
}

.bell:hover,
.bell[aria-expanded='true'] {
  background: var(--s2);
  color: var(--tx);
}

svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

svg.ringing {
  transform-origin: 50% 3px;
  animation: ring 0.7s var(--ease);
}

@keyframes ring {
  0% { transform: rotate(0); }
  15% { transform: rotate(16deg); }
  30% { transform: rotate(-13deg); }
  45% { transform: rotate(9deg); }
  60% { transform: rotate(-6deg); }
  75% { transform: rotate(3deg); }
  100% { transform: rotate(0); }
}

@media (prefers-reduced-motion: reduce) {
  svg.ringing {
    animation: none;
  }
}

/* Không dùng tên .badge: LandingPage.css khai báo .badge toàn cục và đè màu lên chuông. */
.unread-badge {
  position: absolute;
  top: 4px;
  right: 3px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 9px;
  background: var(--bad);
  color: var(--on-bad);
  font: 600 11px/17px var(--f-head);
  text-align: center;
}

.panel {
  position: absolute;
  right: 0;
  top: calc(100% + 8px);
  z-index: 50;
  display: flex;
  flex-direction: column;
  width: 400px;
  max-height: min(560px, calc(100vh - 100px));
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
}

.panel :deep(h2) {
  font-size: var(--t-md);
  font-weight: 600;
}

.foot {
  padding: var(--s-3) var(--s-4);
  border-top: 1px solid var(--line);
  border-radius: 0 0 var(--r) var(--r);
  text-align: center;
  font-size: var(--t-sm);
}

.foot a {
  color: var(--ac);
}

@media (max-width: 600px) {
  .bell-wrap {
    position: static;
  }

  .panel {
    position: fixed;
    left: var(--s-3);
    right: var(--s-3);
    top: 72px;
    width: auto;
  }
}
</style>
