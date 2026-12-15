<script setup>
import SkeletonCard from '../../../components/common/SkeletonCard.vue'
import { computed, onMounted } from 'vue'
import { useNotificationStore } from '../notificationStore'
import { groupNotifications, NOTIFICATION_TABS } from '../notificationDisplay'
import NotificationItem from './NotificationItem.vue'

defineEmits(['open'])

const notificationStore = useNotificationStore()
const groups = computed(() => groupNotifications(notificationStore.notifications))

function handleListKeydown(event) {
  if (event.key !== 'ArrowDown' && event.key !== 'ArrowUp') return
  const rows = [...event.currentTarget.querySelectorAll('.item')]
  const next = rows[rows.indexOf(document.activeElement) + (event.key === 'ArrowDown' ? 1 : -1)]
  if (next) {
    event.preventDefault()
    next.focus()
  }
}

onMounted(() => notificationStore.load())
</script>

<template>
  <div class="head">
    <slot name="title" />
    <div class="head-actions">
      <button
        type="button"
        class="switch"
        role="switch"
        :aria-checked="notificationStore.unreadOnly"
        @click="notificationStore.setUnreadOnly(!notificationStore.unreadOnly)"
      >
        <span class="track" aria-hidden="true"></span>
        Unread only
      </button>
      <button type="button" class="text-btn" @click="notificationStore.markAllRead()">Mark all as read</button>
    </div>
  </div>

  <div class="tabs" role="tablist">
    <button
      v-for="tab in NOTIFICATION_TABS"
      :key="tab.value"
      type="button"
      class="tab"
      role="tab"
      :aria-selected="notificationStore.category === tab.value"
      @click="notificationStore.setCategory(tab.value)"
    >
      {{ tab.label }}
    </button>
  </div>

  <div class="list" @keydown="handleListKeydown">
    <p v-if="notificationStore.errorMessage" class="state error" role="alert">{{ notificationStore.errorMessage }}</p>

    <template v-else-if="groups.length">
      <section v-for="group in groups" :key="group.label">
        <h3 class="group-title">{{ group.label }}</h3>
        <NotificationItem
          v-for="notification in group.items"
          :key="notification.id"
          :notification="notification"
          @open="$emit('open', $event)"
        />
      </section>
      <button
        v-if="notificationStore.nextCursor !== null"
        type="button"
        class="more"
        :disabled="notificationStore.isLoading"
        @click="notificationStore.load({ append: true })"
      >
        {{ notificationStore.isLoading ? 'Loading…' : 'Load more' }}
      </button>
    </template>

    <div v-else-if="notificationStore.isLoading" class="loading-skeleton">
      <SkeletonCard v-for="placeholder in 3" :key="placeholder" height="64px" plain :label="placeholder === 1 ? 'Loading notifications' : ''" />
    </div>
    <p v-else class="state">
      {{ notificationStore.unreadOnly ? 'You are all caught up.' : 'Nothing here yet.' }}
    </p>
  </div>
</template>

<style scoped>
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding: var(--s-3) var(--s-4);
  border-bottom: 1px solid var(--line);
}

.head-actions {
  display: flex;
  align-items: center;
  gap: var(--s-3);
}

.text-btn {
  font-size: var(--t-xs);
  color: var(--ac);
}

.text-btn:hover {
  text-decoration: underline;
}

.switch {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  height: 32px;
  font-size: var(--t-xs);
  color: var(--tx2);
}

.track {
  position: relative;
  width: 28px;
  height: 16px;
  border-radius: 8px;
  background: var(--s3);
  transition: background 0.2s var(--ease);
}

.track::after {
  content: '';
  position: absolute;
  top: 2px;
  left: 2px;
  width: 12px;
  height: 12px;
  border-radius: 50%;
  background: var(--tx);
  transition: transform 0.2s var(--ease);
}

.switch[aria-checked='true'] .track {
  background: var(--ac);
}

.switch[aria-checked='true'] .track::after {
  transform: translateX(12px);
  background: var(--ac-ink);
}

.tabs {
  display: flex;
  gap: var(--s-1);
  padding: var(--s-2) var(--s-4);
  border-bottom: 1px solid var(--line);
}

.tab {
  flex: 1;
  height: 40px;
  padding: 0 var(--s-2);
  border-radius: var(--r-sm);
  font-size: var(--t-sm);
  color: var(--tx2);
  white-space: nowrap;
  transition: background 0.2s var(--ease), color 0.2s var(--ease);
}

.tab:hover {
  background: var(--s2);
  color: var(--tx);
}

.tab[aria-selected='true'] {
  background: var(--s3);
  color: var(--tx);
  font-weight: 500;
}

.list {
  flex: 1;
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: var(--line2) transparent;
}

.group-title {
  padding: var(--s-3) var(--s-4) var(--s-1);
  font: 500 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.more {
  display: block;
  width: 100%;
  padding: var(--s-3);
  font-size: var(--t-sm);
  color: var(--ac);
}

.more:disabled {
  color: var(--tx2);
}

.state {
  padding: var(--s-5);
  text-align: center;
  font-size: var(--t-sm);
  color: var(--tx2);
}

.state.error {
  color: var(--bad);
}

@media (pointer: coarse), (max-width: 600px) {
  .switch,
  .text-btn {
    min-height: 44px;
  }

  .tab {
    height: 44px;
  }
}

.loading-skeleton {
  display: grid;
  gap: var(--s-2);
  padding: var(--s-3);
}
</style>
