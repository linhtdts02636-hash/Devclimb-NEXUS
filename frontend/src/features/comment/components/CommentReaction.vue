<script setup>
import { computed } from "vue"

const props = defineProps({
  reaction: {
    type: Object,
    default: () => ({ upvotes: 0, downvotes: 0, myReaction: null }),
  },
})

const emit = defineEmits(["toggle"])

// Chuẩn hóa dữ liệu reaction để tránh lỗi khi thiếu field từ API.
const reaction = computed(() => ({
  upvotes: Number.isFinite(props.reaction?.upvotes) ? props.reaction.upvotes : 0,
  downvotes: Number.isFinite(props.reaction?.downvotes) ? props.reaction.downvotes : 0,
  myReaction: props.reaction?.myReaction === "LIKE" || props.reaction?.myReaction === "DISLIKE"
    ? props.reaction.myReaction
    : null,
}))

// Không tự tính state local nữa. Component cha sẽ gọi API và cập nhật reaction theo response server.
function toggle(type) {
  emit("toggle", type)
}
</script>

<template>
  <div class="comment-reaction" role="group" aria-label="Comment reaction">
    <button
      type="button"
      class="comment-reaction__btn"
      :class="{ 'is-active-up': reaction.myReaction === 'LIKE' }"
      :aria-pressed="reaction.myReaction === 'LIKE'"
      @click="toggle('LIKE')"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M7 10v10H4a1 1 0 0 1-1-1v-8a1 1 0 0 1 1-1z" />
        <path d="m7 10 4-7a2 2 0 0 1 2.8 1.9V9h4.4a2 2 0 0 1 2 2.4l-1.3 7A2 2 0 0 1 17 20H7z" />
      </svg>
      <span>{{ reaction.upvotes }}</span>
    </button>

    <button
      type="button"
      class="comment-reaction__btn"
      :class="{ 'is-active-down': reaction.myReaction === 'DISLIKE' }"
      :aria-pressed="reaction.myReaction === 'DISLIKE'"
      @click="toggle('DISLIKE')"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <path d="M7 14V4H4a1 1 0 0 0-1 1v8a1 1 0 0 0 1 1z" />
        <path d="m7 14 4 7a2 2 0 0 0 2.8-1.9V15h4.4a2 2 0 0 0 2-2.4l-1.3-7A2 2 0 0 0 17 4H7z" />
      </svg>
      <span>{{ reaction.downvotes }}</span>
    </button>
  </div>
</template>

<style scoped>
.comment-reaction {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.comment-reaction__btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 30px;
  padding: 4px 10px;
  color: var(--tx2);
  font-size: var(--t-xs);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.comment-reaction__btn:hover {
  color: var(--tx);
  background: var(--s3);
}

.comment-reaction__btn svg {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.comment-reaction__btn.is-active-up {
  color: var(--ac);
  background: var(--ac-soft);
  border-color: color-mix(in srgb, var(--ac) 35%, var(--line2));
}

.comment-reaction__btn.is-active-down {
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 10%, transparent);
  border-color: color-mix(in srgb, var(--bad) 35%, var(--line2));
}
</style>
