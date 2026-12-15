<script setup>
import SkeletonCard from '../../../components/common/SkeletonCard.vue'
import { computed, provide } from "vue"
import CommentComposer from "./CommentComposer.vue"
import { COMMENT_MENTION_KEY } from "../commentMentionKey"
import CommentThread from "./CommentThread.vue"

const props = defineProps({
  // Danh sách comment cấp 1 (đã được page load từ API).
  comments: { type: Array, default: () => [] },
  // Id user hiện tại để xác định chủ comment (chỉ chủ comment mới được sửa/xóa).
  currentUserId: { type: Number, default: null },
  // True khi người xem được xóa comment của người khác.
  canRemoveOthers: { type: Boolean, default: false },
  // Cursor để load thêm comment cấp 1 (mới -> cũ).
  nextCursor: { type: [Number, String], default: null },
  loading: { type: Boolean, default: false },
  loadingMore: { type: Boolean, default: false },
  error: { type: String, default: "" },
  submitting: { type: Boolean, default: false },
  // Draft của ô tạo comment cấp 1 (page điều khiển để clear sau khi tạo thành công).
  draft: { type: String, default: "" },
  // Thành viên cộng đồng để gõ @ gợi ý trong ô soạn comment.
  mentionMembers: { type: Array, default: () => [] },
})

const emit = defineEmits(["update:draft", "create", "reply", "edit", "delete", "react", "report", "load-more", "load-more-replies"])

provide(COMMENT_MENTION_KEY, {
  members: computed(() => props.mentionMembers),
  currentUserId: computed(() => props.currentUserId),
})

const hasMore = computed(() => props.nextCursor != null)
</script>

<template>
  <section class="comment-section" aria-label="Comments">
    <header class="comment-section__header">
      <div>
        <p class="comment-section__eyebrow">Discussion</p>
        <h2 class="comment-section__title">Comments</h2>
      </div>
      <span class="comment-section__sort">Newest</span>
    </header>

    <!-- Form tạo comment cấp 1 cho bài post. -->
    <div class="comment-section__composer">
      <CommentComposer
        :model-value="draft"
        placeholder="Write a comment..."
        submit-label="Comment"
        @update:model-value="emit('update:draft', $event)"
        @submit="(content) => emit('create', content)"
      />
      <p v-if="submitting" class="comment-section__hint">Posting comment...</p>
    </div>

    <p v-if="error" class="comment-section__error">{{ error }}</p>
    <SkeletonCard v-if="loading" height="72px" plain label="Loading comments" />

    <div class="comment-section__list">
      <p v-if="!loading && !comments.length" class="comment-section__empty">No comments yet. Start the discussion.</p>

      <CommentThread
        v-for="comment in comments"
        :key="comment.id"
        :comment="comment"
        :current-user-id="currentUserId"
        :can-remove-others="canRemoveOthers"
        :depth="0"
        @reply="emit('reply', $event)"
        @edit="emit('edit', $event)"
        @delete="emit('delete', $event)"
        @react="emit('react', $event)"
        @report="emit('report', $event)"
        @load-more-replies="emit('load-more-replies', $event)"
      />

      <button
        v-if="hasMore"
        type="button"
        class="comment-section__load-more"
        :disabled="loadingMore"
        @click="emit('load-more')"
      >
        {{ loadingMore ? 'Loading...' : 'Show more comments' }}
      </button>
    </div>
  </section>
</template>

<style scoped>
.comment-section {
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.comment-section__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--s-3);
  margin-bottom: var(--s-4);
}

.comment-section__eyebrow {
  margin: 0 0 4px;
  color: var(--tx2);
  font: 400 11px var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.comment-section__title {
  margin: 0;
  color: var(--tx);
  font: 500 var(--t-lg) var(--f-head);
}

.comment-section__sort {
  color: var(--tx2);
  font-size: var(--t-xs);
}

.comment-section__composer {
  padding-bottom: var(--s-4);
  margin-bottom: var(--s-4);
  border-bottom: 1px solid var(--line);
}

.comment-section__list {
  display: grid;
  gap: 16px;
}

.comment-section__empty,
.comment-section__hint {
  margin: 0;
  color: var(--tx2);
  font-size: var(--t-sm);
}

.comment-section__error {
  margin: 0 0 var(--s-3);
  color: var(--bad);
  font-size: var(--t-sm);
}

.comment-section__load-more {
  justify-self: start;
  padding: 0;
  color: var(--ac);
  font-size: var(--t-sm);
  font-weight: 500;
  background: transparent;
  border: 0;
}

.comment-section__load-more:hover:not(:disabled) {
  text-decoration: underline;
}

.comment-section__load-more:disabled {
  opacity: 0.7;
}
</style>
