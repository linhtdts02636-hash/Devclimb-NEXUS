<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useId } from 'vue'
import { ArcElement, Chart as ChartJS, Tooltip } from 'chart.js'
import { Doughnut } from 'vue-chartjs'

ChartJS.register(ArcElement, Tooltip)

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  items: { type: Array, default: () => [] },
  labelMap: { type: Object, default: () => ({}) },
  // compact dùng cho hàng donut 2 cột ở Overview; badge giữ các chỉ số phụ như "4 new in range".
  compact: { type: Boolean, default: false },
  badge: { type: String, default: '' },
})

// Map mã label backend sang CSS variable để chart và legend đổi màu theo theme.
const COLOR_TOKENS = {
  PUBLIC: ['--ac', '#2554e8'],
  PRIVATE: ['--tx2', '#66665f'],
  EASY: ['--ok', '#14804a'],
  MEDIUM: ['--ac', '#2554e8'],
  HARD: ['--warn', '#9a6a00'],
}
// Dùng khi backend trả label mới chưa có trong bảng màu chính.
const FALLBACK_COLORS = [
  ['--ac', '#2554e8'],
  ['--tx2', '#66665f'],
  ['--warn', '#9a6a00'],
  ['--ok', '#14804a'],
]

const titleId = useId()
const themeVersion = ref(0)
let themeObserver = null

// Đọc giá trị màu thật từ CSS variable; canvas không dùng được var() trực tiếp.
function readColor(token, fallback) {
  if (typeof document === 'undefined') return fallback
  return getComputedStyle(document.documentElement).getPropertyValue(token).trim() || fallback
}

const displayItems = computed(() => {
  // Chart.js không đọc được CSS variable trong canvas, nên đổi theme phải đọc lại màu.
  void themeVersion.value
  return props.items.map((item, index) => {
    const [token, fallback] = COLOR_TOKENS[item.label] ?? FALLBACK_COLORS[index % FALLBACK_COLORS.length]
    return {
      ...item,
      count: Number(item.count || 0),
      displayLabel: props.labelMap[item.label] ?? item.label,
      color: readColor(token, fallback),
    }
  })
})

// Tổng dùng cho phần trăm trong legend, tooltip và số ở giữa doughnut.
const totalCount = computed(() =>
  displayItems.value.reduce((sum, item) => sum + item.count, 0),
)

// Làm tròn phần trăm và tránh chia cho 0 khi chưa có dữ liệu.
function toPercent(count, total) {
  return total > 0 ? Math.round((count / total) * 100) : 0
}

onMounted(() => {
  if (typeof MutationObserver === 'undefined') return

  // Lắng nghe đổi data-theme trên <html> để đọc lại màu và vẽ lại canvas.
  themeObserver = new MutationObserver(() => {
    themeVersion.value += 1
  })
  themeObserver.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] })
})

onBeforeUnmount(() => {
  themeObserver?.disconnect()
})

// Chart.js chỉ nhận mảng data/màu đã xử lý, không nhận item gốc từ backend.
const chartData = computed(() => ({
  labels: displayItems.value.map((item) => item.displayLabel),
  datasets: [
    {
      data: displayItems.value.map((item) => item.count),
      backgroundColor: displayItems.value.map((item) => item.color),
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
        // Tooltip hiển thị cả số lượng và phần trăm trên tổng.
        label(context) {
          const value = Number(context.raw || 0)
          return ` ${context.label}: ${value} (${toPercent(value, totalCount.value)}%)`
        },
      },
    },
  },
}

// Tóm tắt cho ARIA vì canvas không đọc được nội dung biểu đồ.
const chartSummary = computed(() =>
  displayItems.value
    .map((item) => `${item.displayLabel}: ${item.count}`)
    .join('. '),
)

function formatPercent(count) {
  return `${toPercent(count, totalCount.value)}%`
}
</script>

<template>
  <section class="chart-card" :class="{ compact }" :aria-labelledby="titleId">
    <header class="chart-head">
      <div>
        <h2 :id="titleId" class="chart-title">{{ title }}</h2>
        <p v-if="subtitle" class="chart-sub">{{ subtitle }}</p>
      </div>
      <div class="chart-head-meta">
        <span v-if="badge" class="chart-badge">{{ badge }}</span>
        <span class="chart-total">{{ totalCount }} total</span>
      </div>
    </header>

    <p v-if="!totalCount" class="chart-empty" role="status">No data to chart yet.</p>

    <div v-else class="chart-body">
      <div class="chart-box" role="img" :aria-label="`${title}: ${chartSummary}`">
        <Doughnut :data="chartData" :options="chartOptions" />
        <div class="chart-center" aria-hidden="true">
          <strong class="chart-center-val">{{ totalCount }}</strong>
          <span class="chart-center-label">total</span>
        </div>
      </div>

      <ul class="legend">
        <li v-for="item in displayItems" :key="item.label" class="legend-row">
          <span class="legend-label">
            <span class="dot" :style="{ background: item.color }"></span>
            <span>{{ item.displayLabel }}</span>
          </span>
          <span class="legend-val">
            {{ item.count }}
            <span class="legend-pct">({{ formatPercent(item.count) }})</span>
          </span>
        </li>
      </ul>
    </div>
  </section>
</template>

<style scoped>
.chart-card {
  display: flex;
  flex-direction: column;
  min-width: 0;
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.chart-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--s-3);
  padding-bottom: var(--s-3);
  border-bottom: 1px solid var(--line);
}

.chart-title {
  font: 500 var(--t-md) / 1.2 var(--f-head);
  letter-spacing: -0.01em;
}

.chart-sub {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.chart-total {
  flex: none;
  font: 400 var(--t-xs) var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx2);
}

.chart-head-meta {
  display: flex;
  flex: none;
  flex-wrap: wrap;
  align-items: center;
  justify-content: flex-end;
  gap: var(--s-2);
}

.chart-badge {
  padding: 1px var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  background: var(--s2);
  border-radius: 999px;
  white-space: nowrap;
}

.chart-body {
  display: flex;
  flex: 1;
  flex-direction: column;
  justify-content: center;
}

.chart-box {
  position: relative;
  height: 180px;
  margin: var(--s-4) auto var(--s-3);
}

.chart-card.compact .chart-box {
  width: 120px;
  height: 120px;
}

.chart-card.compact .chart-center-val {
  font-size: 18px;
}

.chart-card.compact .chart-empty {
  min-height: 120px;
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
  font: 500 22px / 1.1 var(--f-mono);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.02em;
  color: var(--tx);
}

.chart-center-label {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.chart-empty {
  display: grid;
  flex: 1;
  min-height: 180px;
  place-items: center;
  color: var(--tx2);
  font: 400 var(--t-sm) var(--f-head);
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
  flex: none;
  border-radius: 50%;
}

.legend-val {
  font: 400 var(--t-xs) var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx);
}

.legend-pct {
  color: var(--tx2);
}
</style>
