<script setup>
// Card hiển thị thuần túy; tone chỉ đổi màu số liệu, không xử lý dữ liệu.
defineProps({
  label: { type: String, required: true },
  value: { type: [String, Number], required: true },
  hint: { type: String, default: '' },
  tone: { type: String, default: '' },
})
</script>

<template>
  <article class="stat-card" :class="tone">
    <p class="stat-label">{{ label }}</p>
    <p class="stat-value">{{ value }}</p>
    <p v-if="hint" class="stat-hint">{{ hint }}</p>
  </article>
</template>

<style scoped>
.stat-card {
  min-width: 0;
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.stat-label {
  font: 500 var(--t-xs) var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.stat-value {
  margin-top: var(--s-2);
  font: 500 28px / 1.1 var(--f-head);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.03em;
  color: var(--tx);
}

.stat-hint {
  margin-top: var(--s-1);
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.stat-card.accent .stat-value {
  color: var(--ac);
}

.stat-card.success .stat-value {
  color: var(--ok);
}

.stat-card.warning .stat-value {
  color: var(--warn);
}

.stat-card.danger .stat-value {
  color: var(--bad);
}
</style>
