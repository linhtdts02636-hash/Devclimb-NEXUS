<script setup>
import { computed } from 'vue'
import { formatRelativeTime } from '../../../composables/useRelativeTime'
import { iconPathOf } from '../notificationDisplay'

const props = defineProps({
  notification: { type: Object, required: true },
})
defineEmits(['open'])

// Tên người và tên cộng đồng in đậm, phần còn lại giữ nguyên chữ do backend tạo.
const segments = computed(() => {
  const { content, actorName } = props.notification
  const pattern = new RegExp(`(c/[\\w-]+${actorName ? `|^${actorName.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}` : ''})`, 'g')
  return content.split(pattern).filter(Boolean).map((text) => ({
    text,
    strong: text.startsWith('c/') || text === actorName,
  }))
})
</script>

<template>
  <button
    type="button"
    class="item"
    :class="{ unread: !notification.read, important: notification.important }"
    @click="$emit('open', notification)"
  >
    <span class="icon" aria-hidden="true">
      <svg viewBox="0 0 24 24"><path :d="iconPathOf(notification.kind)" /></svg>
    </span>
    <span class="body">
      <span class="text">
        <span v-if="!notification.read" class="sr">Unread. </span>
        <template v-for="(segment, index) in segments" :key="index">
          <strong v-if="segment.strong">{{ segment.text }}</strong>
          <template v-else>{{ segment.text }}</template>
        </template>
      </span>
      <span class="time">{{ formatRelativeTime(notification.createdAt) }}</span>
    </span>
  </button>
</template>

<style scoped>
.item {
  position: relative;
  display: flex;
  gap: var(--s-3);
  width: 100%;
  padding: var(--s-3) var(--s-4);
  text-align: left;
}

.item:hover {
  background: var(--s2);
}

.item.unread::before {
  content: '';
  position: absolute;
  left: 6px;
  top: 50%;
  width: 6px;
  height: 6px;
  margin-top: -3px;
  border-radius: 50%;
  background: var(--ac);
}

.item.unread .text {
  font-weight: 500;
}

.item.important {
  background: color-mix(in srgb, var(--bad) 11%, transparent);
}

.item.important::before {
  background: var(--bad);
}

.icon {
  flex: none;
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: var(--s3);
  color: var(--tx2);
}

.item.important .icon {
  background: var(--bad);
  color: var(--on-bad);
}

svg {
  width: 17px;
  height: 17px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.body {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}

.text {
  font-size: var(--t-sm);
  line-height: 1.4;
  overflow-wrap: anywhere;
}

.text strong {
  font-weight: 600;
}

.time {
  margin-top: 2px;
  font-size: var(--t-xs);
  color: var(--tx2);
}

.sr {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip-path: inset(50%);
  white-space: nowrap;
}
</style>
