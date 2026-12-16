<script setup>
import { computed, ref } from 'vue'
import { ArcElement, Chart as ChartJS, Tooltip } from 'chart.js'
import { Doughnut } from 'vue-chartjs'

ChartJS.register(ArcElement, Tooltip)

const props = defineProps({
  languages: { type: Array, default: () => [] },
  difficulties: { type: Array, default: () => [] },
})

const mode = ref('languages') // 'languages' | 'difficulty'

const activeItems = computed(() =>
  mode.value === 'languages' ? props.languages : props.difficulties,
)

const totalCount = computed(() =>
  activeItems.value.reduce((sum, item) => sum + Number(item.count || 0), 0),
)

const chartData = computed(() => ({
  labels: activeItems.value.map((item) => item.label),
  datasets: [
    {
      data: activeItems.value.map((item) => item.count),
      backgroundColor: activeItems.value.map((item) => item.color),
      borderColor: 'transparent',
      borderWidth: 2,
      hoverOffset: 4,
    },
  ],
}))

const chartOptions = {
  responsive: true,
  maintainAspectRatio: false,
  cutout: '64%',
  plugins: {
    legend: { display: false },
    tooltip: {
      callbacks: {
        label(context) {
          const value = Number(context.raw || 0)
          const sum = context.dataset.data.reduce((a, b) => a + Number(b || 0), 0)
          const pct = sum > 0 ? Math.round((value / sum) * 100) : 0
          return ` ${context.label}: ${value} (${pct}%)`
        },
      },
    },
  },
}

function toggleMode() {
  mode.value = mode.value === 'languages' ? 'difficulty' : 'languages'
}

function formatPercent(count) {
  if (!totalCount.value) return '0%'
  return `${Math.round((Number(count || 0) / totalCount.value) * 100)}%`
}
</script>

<template>
  <section class="chart-card">
    <header class="chart-head">
      <div>
        <h2 class="chart-title">
          {{ mode === 'languages' ? 'Languages' : 'Difficulty' }}
        </h2>
        <p class="chart-sub">{{ totalCount }} solved puzzles</p>
      </div>
      <button class="toggle-btn" type="button" @click="toggleMode">
        {{ mode === 'languages' ? 'Difficulty' : 'Languages' }}
      </button>
    </header>

    <div class="chart-box">
      <Doughnut :data="chartData" :options="chartOptions" />
      <div class="chart-center" aria-hidden="true">
        <strong class="chart-center-val">{{ totalCount }}</strong>
        <span class="chart-center-label">solved</span>
      </div>
    </div>

    <ul class="legend">
      <li v-for="item in activeItems" :key="item.label" class="legend-row">
        <span class="legend-label">
          <span class="dot" :style="{ background: item.color }"></span>
          <span>{{ item.label }}</span>
        </span>
        <span class="legend-val">
          {{ item.count }} <span class="legend-pct">({{ formatPercent(item.count) }})</span>
        </span>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.chart-card {
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.chart-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  padding-bottom: var(--s-3);
  border-bottom: 1px solid var(--line);
}

.chart-title {
  font: 500 var(--t-md) / 1.2 var(--f-head);
  letter-spacing: -0.01em;
}

.chart-sub {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.toggle-btn {
  height: 30px;
  padding: 0 var(--s-3);
  border-radius: var(--r-sm);
  background: var(--s2);
  border: 1px solid var(--line2);
  font: 500 var(--t-xs) var(--f-head);
  color: var(--tx);
  transition: background 0.15s var(--ease);
}

.toggle-btn:hover {
  background: var(--s3);
}

.chart-box {
  position: relative;
  height: 190px;
  margin: var(--s-4) auto;
}

.chart-center {
  position: absolute;
  inset: 0;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  pointer-events: none;
}

.chart-center-val {
  font: 500 22px / 1.1 var(--f-head);
  letter-spacing: -0.02em;
  color: var(--tx);
}

.chart-center-label {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.legend {
  display: flex;
  flex-direction: column;
  gap: var(--s-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.legend-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  font-size: var(--t-sm);
}

.legend-label {
  display: inline-flex;
  align-items: center;
  gap: var(--s-2);
  color: var(--tx);
}

.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex: none;
}

.legend-val {
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx);
}

.legend-pct {
  color: var(--tx2);
}
</style>
