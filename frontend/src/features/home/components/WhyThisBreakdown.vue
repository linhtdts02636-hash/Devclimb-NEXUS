<script setup>
import { computed } from 'vue'

// Bảng giải thích điểm gợi ý ("Why this?") hiển thị trực tiếp bên trong từng thẻ feed.
const props = defineProps({
  itemId: { type: String, required: true },
  score: { type: Array, default: () => [] },
  reason: { type: String, default: '' },
})

const totalScore = computed(() => props.score.reduce((sum, entry) => sum + entry[1], 0))

function barWidth(weight) {
  if (!totalScore.value) return '0%'
  return `${Math.round((weight / totalScore.value) * 100)}%`
}
</script>

<template>
  <div class="score" :id="`sc-${itemId}`">
    <div v-for="[label, weight] in score" :key="label">
      <span>{{ label }}</span>
      <i :style="{ '--w': barWidth(weight) }" />
      <span>{{ weight.toFixed(2) }}</span>
    </div>
    <div class="tot">
      <span>score</span>
      <span />
      <span>{{ totalScore.toFixed(2) }}</span>
    </div>
    <p>{{ reason }}. Items are ranked by this score, highest first.</p>
  </div>
</template>

<style scoped>
.score {
  display: grid;
  gap: 6px;
  padding: var(--s-3) var(--s-4);
  background: var(--s2);
  border-radius: var(--r-sm);
}

.score div {
  display: grid;
  grid-template-columns: 120px 1fr 44px;
  gap: var(--s-3);
  align-items: center;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.score i {
  height: 6px;
  border-radius: 3px;
  background: var(--s3);
  overflow: hidden;
  display: block;
}

.score i::before {
  content: '';
  display: block;
  height: 100%;
  width: var(--w);
  background: var(--ac);
  border-radius: 3px;
}

.score span:last-child {
  text-align: right;
  color: var(--tx);
  font-variant-numeric: tabular-nums;
}

.score .tot {
  border-top: 1px solid var(--line2);
  padding-top: 6px;
  margin-top: 2px;
  color: var(--tx);
}

.score p {
  font: 400 var(--t-xs) / 1.5 var(--f-head);
  color: var(--tx2);
}

@media (max-width: 600px) {
  .score div {
    grid-template-columns: 96px 1fr 40px;
  }
}
</style>
