<script setup>
import { computed } from 'vue'

const props = defineProps({
  tags: { type: Array, default: () => [] },
})

const sortedTags = computed(() =>
  [...props.tags]
    .sort((a, b) => Number(b.count || 0) - Number(a.count || 0))
    .slice(0, 15),
)
</script>

<template>
  <section class="tags-card">
    <header class="card-head">
      <div>
        <h2 class="card-title">Most Solved Tags</h2>
        <p class="card-sub">Top {{ sortedTags.length }} topics</p>
      </div>
    </header>

    <ul v-if="sortedTags.length" class="tag-list">
      <li v-for="tag in sortedTags" :key="tag.label" class="tag-pill">
        <span class="tag-name">#{{ tag.label }}</span>
        <span class="tag-count">{{ tag.count }}</span>
      </li>
    </ul>

    <p v-else class="empty">No solved tags yet.</p>
  </section>
</template>

<style scoped>
.tags-card {
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  padding-bottom: var(--s-3);
  border-bottom: 1px solid var(--line);
}

.card-title {
  font: 500 var(--t-md) / 1.2 var(--f-head);
  letter-spacing: -0.01em;
}

.card-sub {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-mono);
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

.tag-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--s2);
  border: 1px solid var(--line);
  font: 400 var(--t-xs) var(--f-mono);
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
