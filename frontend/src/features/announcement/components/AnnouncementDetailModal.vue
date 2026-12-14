<script setup>
import { computed } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { formatFullDate } from '../../../composables/useRelativeTime'
import AnnouncementTypeBadge from './AnnouncementTypeBadge.vue'

const props = defineProps({
  open: { type: Boolean, default: false },
  announcement: { type: Object, default: null },
  admin: { type: Boolean, default: false },
  canPin: { type: Boolean, default: true },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
})

const emit = defineEmits(['update:open', 'close', 'edit', 'pin', 'unpin'])

const pinDisabled = computed(() => Boolean(props.announcement) && !props.announcement.pinned && !props.canPin)
const pinLabel = computed(() => {
  if (props.announcement?.pinned) return 'Unpin'
  return 'Pin'
})
const pinTitle = computed(() => {
  if (props.announcement?.pinned) return 'Unpin announcement'
  if (pinDisabled.value) return 'Unpin an announcement first (5/5 pinned)'
  return 'Pin announcement'
})

function togglePin() {
  if (!props.announcement || pinDisabled.value) return
  emit(props.announcement.pinned ? 'unpin' : 'pin', props.announcement)
}
</script>

<template>
  <BaseModal
    :open="open"
    size="lg"
    title="Announcement"
    @update:open="emit('update:open', $event)"
    @close="emit('close')"
  >
    <div v-if="announcement" class="detail">
      <div class="detail-badges">
        <AnnouncementTypeBadge :type="announcement.type" />
        <span v-if="announcement.pinned" class="pinned-badge">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M9 4h6l-1 6 3 3v2H7v-2l3-3-1-6zM12 15v5" />
          </svg>
          Pinned
        </span>
        <span v-if="admin && announcement.published === false" class="draft-badge">Draft</span>
      </div>

      <h1 class="detail-title">{{ announcement.title }}</h1>

      <div class="detail-meta">
        <Avatar
          type="user"
          :src="announcement.author?.imageUrl"
          :name="announcement.author?.name"
          :size="24"
          :show-name="false"
          :clickable="false"
        />
        <span class="author">{{ announcement.author?.name }}</span>
        <span class="dot" aria-hidden="true">·</span>
        <span>Created {{ formatFullDate(announcement.createdAt) }}</span>
        <template v-if="announcement.updatedAt">
          <span class="dot" aria-hidden="true">·</span>
          <span>Updated {{ formatFullDate(announcement.updatedAt) }}</span>
        </template>
      </div>

      <div class="divider" aria-hidden="true"></div>

      <p v-if="error" class="state error" role="alert">{{ error }}</p>
      <div v-else-if="loading && !announcement.content" class="skeleton" aria-label="Loading announcement">
        <span class="skeleton-line"></span>
        <span class="skeleton-line"></span>
        <span class="skeleton-line short"></span>
      </div>
      <div v-else class="detail-content">{{ announcement.content }}</div>
    </div>

    <p v-else-if="error" class="state error" role="alert">{{ error }}</p>
    <div v-else class="skeleton" aria-label="Loading announcement">
      <span class="skeleton-line"></span>
      <span class="skeleton-line"></span>
      <span class="skeleton-line short"></span>
    </div>

    <template #footer>
      <template v-if="admin && announcement">
        <button type="button" class="btn" @click="emit('edit', announcement)">Edit</button>
        <button
          type="button"
          class="btn"
          :disabled="pinDisabled"
          :title="pinTitle"
          @click="togglePin"
        >
          {{ pinLabel }}
        </button>
      </template>
      <button type="button" class="btn p" @click="emit('close')">Close</button>
    </template>
  </BaseModal>
</template>

<style scoped>
.detail {
  display: flex;
  flex-direction: column;
  gap: var(--s-3);
}

.detail-badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--s-2);
}

.pinned-badge {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  color: var(--tx2);
  font: 500 10px / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.pinned-badge svg {
  width: 12px;
  height: 12px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.draft-badge {
  padding: 2px 8px;
  border: 1px solid color-mix(in srgb, var(--warn) 34%, transparent);
  border-radius: 999px;
  color: var(--warn);
  font: 500 10px / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.detail-title {
  font: 600 26px / 1.25 var(--f-head);
  letter-spacing: -0.025em;
  /* Title dài hoặc một từ không có khoảng trắng vẫn phải xuống dòng, không tràn ngang. */
  overflow-wrap: anywhere;
  word-break: break-word;
}

.detail-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  color: var(--tx2);
  font: 400 11px / 1.5 var(--f-mono);
}

.author {
  color: var(--tx);
  font: 500 12px var(--f-head);
}

.dot {
  color: var(--tx3);
}

.divider {
  height: 1px;
  background: var(--line);
}

.detail-content {
  color: var(--tx);
  font-size: 15px;
  line-height: 1.7;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.state.error {
  padding: var(--s-3) var(--s-4);
  border: 1px solid color-mix(in srgb, var(--bad) 30%, transparent);
  border-radius: var(--r-sm);
  background: color-mix(in srgb, var(--bad) 9%, transparent);
  color: var(--bad);
  font-size: var(--t-sm);
}

.skeleton {
  display: flex;
  flex-direction: column;
  gap: var(--s-2);
  padding: var(--s-2) 0;
}

.skeleton-line {
  height: 12px;
  border-radius: 6px;
  background: linear-gradient(90deg, var(--s2), var(--s3), var(--s2));
  background-size: 200% 100%;
  animation: shimmer 1.4s linear infinite;
}

.skeleton-line.short {
  width: 62%;
}

@keyframes shimmer {
  to {
    background-position: -200% 0;
  }
}
</style>
