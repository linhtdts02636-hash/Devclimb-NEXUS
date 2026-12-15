<script setup>
defineProps({
  tags: { type: Array, default: () => [] },
  error: { type: String, default: '' },
})
</script>

<template>
  <section class="card">
    <h2>Community tags</h2>
    <p v-if="error" class="empty">{{ error }}</p>
    <ul v-else-if="tags.length" class="topics">
      <li v-for="tag in tags" :key="tag.name">{{ tag.name }}</li>
    </ul>
    <p v-else class="empty">No tags yet.</p>
  </section>
</template>

<style scoped>
.card {
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

h2 {
  margin-bottom: var(--s-3);
  font: 400 11px var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.topics {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.topics li {
  padding: 4px var(--s-3);
  font-size: var(--t-xs);
  color: var(--tx2);
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.empty {
  font-size: var(--t-sm);
  color: var(--tx2);
}
</style>
