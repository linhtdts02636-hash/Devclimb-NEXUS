<script setup>
import { computed } from 'vue'

const props = defineProps({
  tags: { type: Array, default: () => [] },
  title: { type: String, default: 'Most Solved Tags' },
  subtitle: { type: String, default: '' },
  emptyText: { type: String, default: 'No tags yet.' },
  limit: { type: Number, default: 15 },
  compact: { type: Boolean, default: false },
})

// Sắp xếp thẻ theo số lượng giảm dần và giới hạn số lượng hiển thị.
const sortedTags = computed(() =>
  [...props.tags]
    .sort((a, b) => Number(b.count || 0) - Number(a.count || 0))
    .slice(0, props.limit),
)

const resolvedSubtitle = computed(() => {
  if (props.subtitle) return props.subtitle
  return `Top ${sortedTags.value.length} topics`
})
</script>

<template>
  <section class="tags-card" :class="{ compact }">
    <header class="card-head">
      <div>
        <h2 class="card-title">{{ title }}</h2>
        <p v-if="!compact || subtitle" class="card-sub">{{ resolvedSubtitle }}</p>
      </div>
    </header>

    <ul v-if="sortedTags.length" class="tag-list">
      <li v-for="tag in sortedTags" :key="tag.label" class="tag-pill">
        <span class="tag-name">#{{ tag.label }}</span>
        <span class="tag-count">{{ tag.count }}</span>
      </li>
    </ul>

    <p v-else class="empty">{{ emptyText }}</p>
  </section>
</template>

<style scoped>
.tags-card {
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.tags-card.compact {
  padding: var(--s-3);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  padding-bottom: var(--s-3);
  border-bottom: 1px solid var(--line);
}

.tags-card.compact .card-head {
  padding-bottom: var(--s-2);
}

.card-title {
  font: 500 var(--t-md) / 1.2 var(--f-head);
  letter-spacing: -0.01em;
}

.tags-card.compact .card-title {
  font-size: var(--t-sm);
}

.card-sub {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  margin: var(--s-3) 0 0;
  padding: 0;
  list-style: none;
}

.tags-card.compact .tag-list {
  gap: 6px;
  margin-top: var(--s-2);
}

.tag-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--s2);
  border: 1px solid var(--line);
  font: 400 var(--t-xs) var(--f-head);
}

.tags-card.compact .tag-pill {
  padding: 2px 8px;
}

.tag-name {
  color: var(--tx);
}

.tag-count {
  color: var(--tx2);
}

.empty {
  margin-top: var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
}
</style>
