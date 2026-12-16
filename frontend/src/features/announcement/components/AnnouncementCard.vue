<script setup>
import { computed } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'
import { formatFullDate } from '../../../composables/useRelativeTime'
import AnnouncementTypeBadge from './AnnouncementTypeBadge.vue'

const props = defineProps({
  announcement: { type: Object, required: true },
  admin: { type: Boolean, default: false },
  canPin: { type: Boolean, default: true },
})

const emit = defineEmits(['open', 'edit', 'delete', 'pin', 'unpin'])

const pinDisabled = computed(() => !props.announcement.pinned && !props.canPin)
const pinTitle = computed(() => {
  if (props.announcement.pinned) return 'Unpin announcement'
  if (pinDisabled.value) return 'Unpin an announcement first (5/5 pinned)'
  return 'Pin announcement'
})

function open() {
  emit('open', props.announcement)
}

function onKeydown(event) {
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    open()
  }
}

function togglePin() {
  if (pinDisabled.value) return
  emit(props.announcement.pinned ? 'unpin' : 'pin', props.announcement)
}
</script>

<template>
  <article
    class="announcement-card"
    role="button"
    tabindex="0"
    :aria-label="`Open announcement: ${announcement.title}`"
    @click="open"
    @keydown="onKeydown"
  >
    <div class="card-top">
      <div class="badges">
        <AnnouncementTypeBadge :type="announcement.type" />
        <span v-if="announcement.pinned" class="pinned-badge">
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M9 4h6l-1 6 3 3v2H7v-2l3-3-1-6zM12 15v5" />
          </svg>
          Pinned
        </span>
        <!-- Chỉ admin thấy bản nháp; người dùng thường không nhận được các item này từ API. -->
        <span v-if="admin && announcement.published === false" class="draft-badge">Draft</span>
      </div>

      <div v-if="admin" class="admin-actions" @click.stop>
        <button
          type="button"
          class="icon-btn"
          aria-label="Edit announcement"
          @click.stop="emit('edit', announcement)"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 20h4l10-10-4-4L4 16v4zM13 6l4 4" />
          </svg>
        </button>
        <!-- Xóa cứng chỉ dành cho admin; stop để không mở popup chi tiết. -->
        <button
          type="button"
          class="icon-btn icon-btn--danger"
          aria-label="Delete announcement"
          @click.stop="emit('delete', announcement)"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6" />
          </svg>
        </button>
        <button
          type="button"
          class="icon-btn"
          :class="{ 'is-active': announcement.pinned }"
          :disabled="pinDisabled"
          :title="pinTitle"
          :aria-label="pinTitle"
          @click.stop="togglePin"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <path d="M9 4h6l-1 6 3 3v2H7v-2l3-3-1-6zM12 15v5" />
          </svg>
        </button>
      </div>
    </div>

    <h3 class="card-title">{{ announcement.title }}</h3>
    <p class="card-summary">{{ announcement.summary }}</p>

    <div class="card-meta">
      <Avatar
        type="user"
        :src="announcement.author?.imageUrl"
        :name="announcement.author?.name"
        :size="22"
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
      <svg class="chevron" viewBox="0 0 24 24" aria-hidden="true">
        <path d="m9 6 6 6-6 6" />
      </svg>
    </div>
  </article>
</template>

<style scoped>
.announcement-card {
  display: flex;
  flex-direction: column;
  gap: var(--s-3);
  min-width: 0;
  padding: 20px;
  border: 1px solid var(--line2);
  border-radius: var(--r);
  background: var(--s1);
  cursor: pointer;
  transition: border-color 0.18s var(--ease), transform 0.18s var(--ease);
}

.announcement-card:hover {
  border-color: color-mix(in srgb, var(--ac) 34%, var(--line2));
  transform: translateY(-1px);
}

.card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
}

.badges {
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
  font: 500 10px / 1.2 var(--f-head);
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
  font: 500 10px / 1.2 var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.admin-actions {
  display: flex;
  gap: 4px;
  flex: none;
}

.icon-btn {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border: 1px solid transparent;
  border-radius: 7px;
  color: var(--tx2);
  transition: background 0.15s var(--ease), color 0.15s var(--ease);
}

.icon-btn:hover:not(:disabled) {
  background: var(--s2);
  color: var(--tx);
}

.icon-btn--danger:hover:not(:disabled) {
  background: color-mix(in srgb, var(--bad) 10%, transparent);
  color: var(--bad);
}

.icon-btn.is-active {
  color: var(--ac);
}

.icon-btn:disabled {
  opacity: 0.38;
}

.icon-btn svg {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.card-title {
  font: 600 20px / 1.3 var(--f-head);
  letter-spacing: -0.02em;
  /* Title dài hoặc một từ không có khoảng trắng vẫn phải xuống dòng, không tràn ngang. */
  overflow-wrap: anywhere;
  word-break: break-word;
}

.card-summary {
  display: -webkit-box;
  overflow: hidden;
  color: var(--tx2);
  font-size: var(--t-sm);
  line-height: 1.55;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.card-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  min-width: 0;
  margin-top: var(--s-1);
  color: var(--tx2);
  font: 400 11px / 1.5 var(--f-head);
}

.author {
  color: var(--tx);
  font: 500 12px var(--f-head);
}

.dot {
  color: var(--tx3);
}

.chevron {
  width: 15px;
  height: 15px;
  margin-left: auto;
  fill: none;
  stroke: var(--tx3);
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

@media (max-width: 600px) {
  .announcement-card {
    padding: var(--s-4);
  }

  .card-title {
    font-size: 17px;
  }

  .card-meta {
    line-height: 1.6;
  }

  .chevron {
    display: none;
  }
}
</style>
