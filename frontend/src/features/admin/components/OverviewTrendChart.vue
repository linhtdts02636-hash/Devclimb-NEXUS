<script setup>
import { computed, onBeforeUnmount, onMounted, ref, useId } from 'vue'
import {
  BarElement,
  CategoryScale,
  Chart as ChartJS,
  Filler,
  LinearScale,
  LineElement,
  PointElement,
  Tooltip,
} from 'chart.js'
import { Bar, Line } from 'vue-chartjs'
import { formatShortStatisticsDate, formatStatisticsDate } from '../adminStatisticsDates'
import { formatChangeRate, trendTotal } from '../adminStatisticsTrend'

ChartJS.register(CategoryScale, LinearScale, PointElement, LineElement, BarElement, Filler, Tooltip)

const props = defineProps({
  title: { type: String, required: true },
  subtitle: { type: String, default: '' },
  points: { type: Array, default: () => [] },
  current: { type: Number, default: 0 },
  changeRate: { type: Number, default: null },
  previousDays: { type: Number, default: 0 },
  unitSingular: { type: String, default: 'item' },
  unitPlural: { type: String, default: 'items' },
})

const titleId = useId()
const chartType = ref('line')
const themeVersion = ref(0)
let themeObserver = null

// Chart.js vẽ vào canvas nên không đọc được CSS variable; phải đổi sang màu thật.
function readColor(token, fallback) {
  if (typeof document === 'undefined') return fallback
  return getComputedStyle(document.documentElement).getPropertyValue(token).trim() || fallback
}

// Chuyển hex token sang rgba để vẽ vùng fill mờ bên dưới đường line.
function withAlpha(hex, alpha) {
  const value = String(hex).replace('#', '')
  if (value.length !== 6) return hex
  const red = Number.parseInt(value.slice(0, 2), 16)
  const green = Number.parseInt(value.slice(2, 4), 16)
  const blue = Number.parseInt(value.slice(4, 6), 16)
  return `rgba(${red}, ${green}, ${blue}, ${alpha})`
}

function formatCount(value) {
  const count = Number(value)
  return (Number.isFinite(count) ? count : 0).toLocaleString('en-US')
}

const total = computed(() => trendTotal(props.points))
const change = computed(() => formatChangeRate(props.changeRate, props.current))

const chartData = computed(() => {
  // Đọc lại màu khi theme đổi để canvas không bị kẹt màu cũ.
  void themeVersion.value
  const accent = readColor('--ac', '#6f93ff')
  const background = readColor('--bg', '#0d0d0c')
  const isBar = chartType.value === 'bar'

  return {
    labels: props.points.map((point) => formatShortStatisticsDate(point.date)),
    datasets: [
      {
        data: props.points.map((point) => Number(point.count || 0)),
        borderColor: isBar ? 'transparent' : accent,
        backgroundColor: isBar ? withAlpha(accent, 0.72) : withAlpha(accent, 0.14),
        fill: !isBar,
        tension: 0.35,
        borderWidth: isBar ? 0 : 2,
        pointRadius: 0,
        pointHoverRadius: 4,
        pointBackgroundColor: accent,
        pointBorderColor: background,
        pointBorderWidth: 2,
        borderRadius: isBar ? 4 : 0,
        maxBarThickness: 18,
        barPercentage: 0.82,
        categoryPercentage: 0.9,
      },
    ],
  }
})

const chartOptions = computed(() => {
  void themeVersion.value
  const accent = readColor('--ac', '#6f93ff')
  const line = readColor('--line', 'rgba(255,255,255,.07)')
  const line2 = readColor('--line2', 'rgba(255,255,255,.13)')
  const surface = readColor('--s1', '#151514')
  const text = readColor('--tx', '#ecebe6')
  const muted = readColor('--tx2', '#9c9b93')
  const reduceMotion = typeof window !== 'undefined'
    && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches

  return {
    responsive: true,
    maintainAspectRatio: false,
    animation: reduceMotion ? false : { duration: 300 },
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: { display: false },
      tooltip: {
        displayColors: false,
        backgroundColor: surface,
        borderColor: line2,
        borderWidth: 1,
        titleColor: text,
        bodyColor: muted,
        padding: 10,
        callbacks: {
          title(items) {
            const point = props.points[items[0]?.dataIndex]
            return point ? formatStatisticsDate(point.date) : ''
          },
          label(context) {
            const value = Number(context.parsed.y || 0)
            const unit = value === 1 ? props.unitSingular : props.unitPlural
            return `${formatCount(value)} ${unit}`
          },
        },
      },
    },
    scales: {
      x: {
        grid: { display: false },
        border: { display: false },
        ticks: {
          color: muted,
          maxTicksLimit: 8,
          maxRotation: 0,
          autoSkip: true,
          font: { family: 'Geist Mono, ui-monospace, monospace', size: 10 },
        },
      },
      y: {
        beginAtZero: true,
        suggestedMax: 1,
        grid: { color: line },
        border: { display: false },
        ticks: {
          color: muted,
          precision: 0,
          maxTicksLimit: 5,
          font: { family: 'Geist Mono, ui-monospace, monospace', size: 10 },
        },
      },
    },
    // Accent được giữ trong options để Chart.js dùng cho các phần tử tương tác.
    elements: {
      line: { borderColor: accent },
    },
  }
})

const chartSummary = computed(() => {
  const first = props.points[0]?.date
  const last = props.points[props.points.length - 1]?.date
  const unit = total.value === 1 ? props.unitSingular : props.unitPlural
  if (!first || !last) return `${props.title}: no data in this range`
  return `${props.title}: ${formatCount(total.value)} ${unit} from ${formatStatisticsDate(first)} to ${formatStatisticsDate(last)}`
})

onMounted(() => {
  if (typeof MutationObserver === 'undefined') return

  // Đổi theme trên <html> phải vẽ lại canvas với màu mới.
  themeObserver = new MutationObserver(() => {
    themeVersion.value += 1
  })
  themeObserver.observe(document.documentElement, { attributes: true, attributeFilter: ['data-theme'] })
})

onBeforeUnmount(() => {
  themeObserver?.disconnect()
})
</script>

<template>
  <section class="trend-card" :aria-labelledby="titleId">
    <header class="trend-head">
      <div class="trend-copy">
        <p :id="titleId" class="trend-kicker">{{ title }}</p>
        <div class="trend-big">
          <strong>{{ formatCount(total) }}</strong>
          <span class="delta" :class="change.tone">{{ change.label }}</span>
          <span v-if="previousDays > 0" class="trend-compare">vs previous {{ previousDays }} days</span>
        </div>
        <p v-if="subtitle" class="trend-sub">{{ subtitle }}</p>
      </div>

      <div class="seg" role="group" aria-label="Chart type">
        <button
          type="button"
          :aria-pressed="chartType === 'line' ? 'true' : 'false'"
          @click="chartType = 'line'"
        >
          Line
        </button>
        <button
          type="button"
          :aria-pressed="chartType === 'bar' ? 'true' : 'false'"
          @click="chartType = 'bar'"
        >
          Bars
        </button>
      </div>
    </header>

    <div class="trend-chart" role="img" :aria-label="chartSummary">
      <Line v-if="chartType === 'line'" :data="chartData" :options="chartOptions" />
      <Bar v-else :data="chartData" :options="chartOptions" />
    </div>

    <p v-if="!total" class="trend-note" role="status">No new activity in this range.</p>
  </section>
</template>

<style scoped>
.trend-card {
  display: grid;
  gap: var(--s-4);
  min-width: 0;
  padding: var(--s-5);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.trend-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--s-4);
  flex-wrap: wrap;
}

.trend-copy {
  min-width: 0;
}

.trend-kicker {
  font: 400 11px var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.trend-big {
  display: flex;
  align-items: baseline;
  flex-wrap: wrap;
  gap: var(--s-3);
  margin-top: var(--s-1);
}

.trend-big strong {
  font: 500 36px / 1 var(--f-head);
  font-variant-numeric: tabular-nums;
  letter-spacing: -0.03em;
  color: var(--tx);
}

.trend-compare {
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.trend-sub {
  margin-top: var(--s-2);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.delta {
  flex: none;
  padding: 1px 6px;
  font: 400 11px var(--f-head);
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

.seg {
  display: flex;
  flex: none;
  gap: 2px;
  padding: 2px;
  background: var(--s2);
  border-radius: var(--r-sm);
}

.seg button {
  height: 28px;
  padding: 0 var(--s-3);
  font: 500 var(--t-xs) var(--f-head);
  color: var(--tx2);
  border-radius: 6px;
}

.seg button[aria-pressed='true'] {
  color: var(--tx);
  background: var(--s1);
  box-shadow: 0 0 0 1px var(--line2);
}

.trend-chart {
  position: relative;
  height: 280px;
  min-width: 0;
}

.trend-note {
  font: 400 var(--t-xs) var(--f-head);
  text-align: center;
  color: var(--tx2);
}

@media (max-width: 640px) {
  .trend-card {
    padding: var(--s-4);
  }

  .trend-big strong {
    font-size: 30px;
  }

  .trend-chart {
    height: 220px;
  }
}
</style>
