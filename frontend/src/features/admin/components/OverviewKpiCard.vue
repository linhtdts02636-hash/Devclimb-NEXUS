count<script setup>
import { computed } from 'vue'
import { buildSparklinePath, formatChangeRate } from '../adminStatisticsTrend'

// Card KPI vừa hiển thị số liệu vừa là nút chọn metric cho hero chart.
const props = defineProps({
  metric: { type: String, required: true },
  label: { type: String, required: true },
  value: { type: Number, default: 0 },
  current: { type: Number, default: 0 },
  changeRate: { type: Number, default: null },
  points: { type: Array, default: () => [] },
  meta: { type: String, default: '' },
  selected: { type: Boolean, default: false },
})

const emit = defineEmits(['select'])

const sparklinePath = computed(() => buildSparklinePath(props.points))
const change = computed(() => formatChangeRate(props.changeRate, props.current))

function formatCount(value) {
  const count = Number(value)
  return (Number.isFinite(count) ? count : 0).toLocaleString('en-US')
}
</script>

<template>
  <button
    type="button"
    class="kpi-card"
    :class="{ selected }"
    :aria-pressed="selected ? 'true' : 'false'"
    @click="emit('select', metric)"
  >
    <span class="kpi-top">
      <span class="kpi-label">{{ label }}</span>
      <span class="delta" :class="change.tone">{{ change.label }}</span>
    </span>
    <span class="kpi-value">{{ formatCount(value) }}</span>
    <svg class="spark" viewBox="0 0 100 28" preserveAspectRatio="none" aria-hidden="true" focusable="false">
      <path :d="sparklinePath" vector-effect="non-scaling-stroke" />
    </svg>
    <span v-if="meta" class="kpi-meta">{{ meta }}</span>
  </button>
</template>

<style scoped>
.kpi-card {
  display: grid;
  gap: var(--s-2);
  min-width: 0;
  padding: var(--s-4);
  text-align: left;
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
  transition: background 0.2s var(--ease), border-color 0.2s var(--ease), box-shadow 0.2s var(--ease);
}

.kpi-card:hover {
  background: var(--s2);
}

.kpi-card.selected {
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
}

.kpi-label {
  font: 400 11px var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.kpi-value {
  font: 500 28px / 1 var(--f-mono);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
  color: var(--tx);
}

.spark {
  display: block;
  width: 100%;
  height: 30px;
}

.spark path {
  fill: none;
  stroke: var(--tx2);
  stroke-width: 1.5;
  stroke-linejoin: round;
  stroke-linecap: round;
}

.kpi-card.selected .spark path {
  stroke: var(--ac);
}

.kpi-meta {
  font: 400 var(--t-xs) var(--f-mono);
  line-height: 1.4;
  color: var(--tx2);
}

.delta {
  flex: none;
  padding: 1px 6px;
  font: 400 11px var(--f-mono);
  font-variant-numeric: tabular-nums;
  border-radius: 999px;
}

.delta.up {
  color: var(--ok);
  background: color-mix(in srgb, var(--ok) 14%, transparent);
}

.delta.down {
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 14%, transparent);
}

.delta.flat {
  color: var(--tx2);
  background: var(--s2);
}
</style>
