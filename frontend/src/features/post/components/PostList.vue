<script setup>
import SkeletonCard from '../../../components/common/SkeletonCard.vue'
import PostCard from '../../../components/common/PostCard.vue'

defineProps({
  posts: {
    type: Array,
    default: () => [],
  },
  loading: {
    type: Boolean,
    default: false,
  },
  error: {
    type: String,
    default: '',
  },
  currentUserId: {
    type: Number,
    default: null,
  },
  canRemoveOthers: {
    type: Boolean,
    default: false,
  },
  canPin: {
    type: Boolean,
    default: false,
  },
  canWarn: {
    type: Boolean,
    default: false,
  },
  canReport: {
    type: Boolean,
    default: false,
  },
  images: {
    type: Array,
    default: () => [],
  },
})

defineEmits(['retry', 'edit', 'delete', 'pin', 'warn', 'report', 'comment'])
</script>

<template>
  <div class="post-list" :aria-busy="loading">
    <template v-if="loading">
      <SkeletonCard v-for="index in 3" :key="`skeleton-${index}`" height="180px" :label="index === 1 ? 'Loading posts…' : ''" />
    </template>

    <div v-else-if="error" class="post-state post-state--error" role="alert">
      <h2 class="post-state__title">Couldn't load posts</h2>
      <p class="post-state__text">{{ error }}</p>
      <button type="button" class="btn" @click="$emit('retry')">Try again</button>
    </div>

    <div v-else-if="posts.length === 0" class="post-state post-state--empty">
      <h2 class="post-state__title">No posts yet</h2>
      <p class="post-state__text">Be the first to share in this community.</p>
    </div>

    <template v-else>
      <PostCard
        v-for="post in posts"
        :key="post.id"
        :post="post"
        :images="post.images?.length ? post.images : images"
        :files="post.files ?? []"
        :tags="post.tags ?? []"
        :current-user-id="currentUserId"
        :can-remove-others="canRemoveOthers"
        :can-pin="canPin"
        :can-warn="canWarn"
        :can-report="canReport"
        :comment-count="Number(post.commentCount || 0)"
        @edit="$emit('edit', $event)"
        @delete="$emit('delete', $event)"
        @pin="$emit('pin', $event)"
        @warn="$emit('warn', $event)"
        @report="$emit('report', $event)"
        @comment="$emit('comment', $event)"
      />
    </template>
  </div>
</template>

<style scoped>
.post-list {
  display: grid;
  gap: 12px;
}

.post-state {
  display: grid;
  justify-items: start;
  gap: 8px;
  padding: 32px 24px;
  border: 1px solid var(--line2);
  border-radius: var(--r);
  background: var(--s1);
}

.post-state--error {
  border-color: color-mix(in srgb, var(--bad) 36%, var(--line2));
}

.post-state__title {
  font-size: 18px;
  font-weight: 600;
}

.post-state__text {
  max-width: 52ch;
  color: var(--tx2);
  font-size: 14px;
  line-height: 1.55;
}

.post-state .btn {
  margin-top: 6px;
}
</style>
