<script setup>
import { useRouter } from 'vue-router'
import { useNotificationStore } from '../notificationStore'
import { destinationOf } from '../notificationDisplay'

const notificationStore = useNotificationStore()
const router = useRouter()

async function openToast() {
  const notification = notificationStore.toast
  if (!notification) return
  notificationStore.markRead(notification)
  notificationStore.dismissToast()
  const destination = destinationOf(notification)
  if (destination) await router.push(destination)
}
</script>

<template>
  <Transition name="toast">
    <div v-if="notificationStore.toast" class="toast" :class="{ important: notificationStore.toast.important }" role="status">
      <button type="button" class="message" @click="openToast">{{ notificationStore.toast.content }}</button>
      <button type="button" class="close" aria-label="Dismiss notification" @click="notificationStore.dismissToast()">×</button>
    </div>
  </Transition>
</template>

<style scoped>
.toast {
  position: fixed;
  right: var(--s-5);
  bottom: var(--s-5);
  z-index: 60;
  display: flex;
  align-items: flex-start;
  gap: var(--s-2);
  max-width: 360px;
  padding: var(--s-3) var(--s-3) var(--s-3) var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
  font-size: var(--t-sm);
}

.toast.important {
  border-color: var(--bad);
}

.message {
  flex: 1;
  text-align: left;
  line-height: 1.4;
}

.close {
  flex: none;
  width: 24px;
  height: 24px;
  border-radius: var(--r-sm);
  color: var(--tx2);
  font-size: var(--t-lg);
  line-height: 1;
}

.close:hover {
  background: var(--s2);
  color: var(--tx);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.25s var(--ease), transform 0.25s var(--ease);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(16px);
}

@media (max-width: 600px) {
  .toast {
    left: var(--s-3);
    right: var(--s-3);
    max-width: none;
  }
}
</style>
