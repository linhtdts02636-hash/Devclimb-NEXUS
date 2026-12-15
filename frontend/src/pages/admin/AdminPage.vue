<script setup>
import { computed, onMounted, ref } from 'vue'
import { describeApiError } from '../../config/apiClient'
import { fetchAdminStatistics } from '../../features/admin/adminStatisticsApi'
import {
  defaultStatisticsRange,
  formatStatisticsDate,
  statisticsRangeDays,
  validateStatisticsRange,
} from '../../features/admin/adminStatisticsDates'
import AdminDateField from '../../features/admin/components/AdminDateField.vue'
import AdminLayout from '../../features/admin/components/AdminLayout.vue'
import AdminMaintenanceCard from '../../features/admin/components/AdminMaintenanceCard.vue'
import AdminOverviewSkeleton from '../../features/admin/components/AdminOverviewSkeleton.vue'
import AdminPageHeader from '../../features/admin/components/AdminPageHeader.vue'
import BreakdownChart from '../../features/admin/components/BreakdownChart.vue'
import OverviewKpiCard from '../../features/admin/components/OverviewKpiCard.vue'
import OverviewTrendChart from '../../features/admin/components/OverviewTrendChart.vue'

const VISIBILITY_LABELS = { PUBLIC: 'Public', PRIVATE: 'Private' }
const DIFFICULTY_LABELS = { EASY: 'Easy', MEDIUM: 'Medium', HARD: 'Hard' }

// Mỗi metric có copy riêng cho hero chart; số liệu vẫn lấy từ response thật.
const METRIC_COPY = {
  users: {
    title: 'New users',
    subtitle: 'Daily accounts created in the selected range.',
    unitSingular: 'user',
    unitPlural: 'users',
  },
  communities: {
    title: 'New communities',
    subtitle: 'Daily communities created in the selected range.',
    unitSingular: 'community',
    unitPlural: 'communities',
  },
  posts: {
    title: 'New posts',
    subtitle: 'Top-level community posts created in the selected range.',
    unitSingular: 'post',
    unitPlural: 'posts',
  },
  submissions: {
    title: 'New submissions',
    subtitle: 'Puzzle attempts recorded in the selected range.',
    unitSingular: 'submission',
    unitPlural: 'submissions',
  },
}

// Trend rỗng dùng chung để template không bị lỗi khi response chưa có trend.
const EMPTY_TREND = { previousInRange: 0, changeRate: null, points: [] }

// Giá trị fallback để template không bị lỗi khi chưa có dữ liệu.
const EMPTY_STATISTICS = {
  range: null,
  users: { total: 0, newInRange: 0, active: 0, locked: 0, trend: EMPTY_TREND },
  communities: { total: 0, newInRange: 0, byVisibility: [], trend: EMPTY_TREND },
  posts: { total: 0, newInRange: 0, trend: EMPTY_TREND },
  puzzles: {
    total: 0,
    newInRange: 0,
    byDifficulty: [],
    submissions: {
      total: 0,
      successful: 0,
      successRate: 0,
      newInRange: 0,
      trend: EMPTY_TREND,
    },
  },
}

const initialRange = defaultStatisticsRange()
const range = ref(initialRange)
const lastRequestedRange = ref(initialRange)
const draftFrom = ref(initialRange.from)
const draftTo = ref(initialRange.to)
const statistics = ref(null)
const isInitialLoading = ref(true)
const isRefreshing = ref(false)
const errorMessage = ref('')
const filterError = ref('')
// Metric đang được chọn cho hero chart; mặc định là Users.
const selectedMetric = ref('users')
// Tăng mỗi lần gọi API để bỏ qua response của request cũ.
let requestId = 0

// Dùng response thật khi có; trước đó dùng số 0 để template luôn render được.
const summary = computed(() => statistics.value ?? EMPTY_STATISTICS)
// Trong lúc tải, disable các nút filter để tránh gửi request chồng nhau.
const isBusy = computed(() => isInitialLoading.value || isRefreshing.value)
const filterInvalid = computed(() => Boolean(filterError.value))
// Chỉ hiển thị khoảng ngày; timezone là chi tiết kỹ thuật, không cần cho người dùng.
const rangeLabel = computed(() => {
  const activeRange = statistics.value?.range ?? range.value
  return `${formatStatisticsDate(activeRange.from)} to ${formatStatisticsDate(activeRange.to)}`
})
const rangeDays = computed(() => statisticsRangeDays(statistics.value?.range ?? range.value))
const visibilityItems = computed(() => summary.value.communities?.byVisibility ?? [])
const difficultyItems = computed(() => summary.value.puzzles?.byDifficulty ?? [])

function countByLabel(items, label) {
  const count = Number(items?.find((item) => item.label === label)?.count ?? 0)
  return Number.isFinite(count) ? count : 0
}

// Empty state chỉ khi mọi nhóm đều bằng 0, tránh che dữ liệu của nhóm khác.
const hasAnyData = computed(() => {
  const value = summary.value
  return value.users.total > 0
    || value.communities.total > 0
    || value.posts.total > 0
    || value.puzzles.total > 0
    || value.puzzles.submissions.total > 0
})
// Backend trả successRate trong khoảng 0..1; đổi sang % để hiển thị.
const successRateLabel = computed(() => {
  const rate = Number(summary.value.puzzles?.submissions?.successRate)
  if (!Number.isFinite(rate)) return '0%'

  const percent = rate * 100
  return `${Number.isInteger(percent) ? percent.toFixed(0) : percent.toFixed(1)}%`
})

// Bốn KPI chính; meta giữ lại các chỉ số cũ như active/locked, public/private, success rate.
const kpiCards = computed(() => {
  const value = summary.value
  const visibility = value.communities?.byVisibility ?? []
  const publicCount = countByLabel(visibility, 'PUBLIC')
  const privateCount = countByLabel(visibility, 'PRIVATE')
  const submissions = value.puzzles?.submissions ?? EMPTY_STATISTICS.puzzles.submissions

  return [
    {
      metric: 'users',
      label: 'Users',
      value: Number(value.users?.total ?? 0),
      current: Number(value.users?.newInRange ?? 0),
      changeRate: value.users?.trend?.changeRate ?? null,
      points: value.users?.trend?.points ?? [],
      meta: `${formatCount(value.users?.newInRange)} new · ${formatCount(value.users?.active)} active · ${formatCount(value.users?.locked)} locked`,
    },
    {
      metric: 'communities',
      label: 'Communities',
      value: Number(value.communities?.total ?? 0),
      current: Number(value.communities?.newInRange ?? 0),
      changeRate: value.communities?.trend?.changeRate ?? null,
      points: value.communities?.trend?.points ?? [],
      meta: `${formatCount(value.communities?.newInRange)} new · ${formatCount(publicCount)} public · ${formatCount(privateCount)} private`,
    },
    {
      metric: 'posts',
      label: 'Posts',
      value: Number(value.posts?.total ?? 0),
      current: Number(value.posts?.newInRange ?? 0),
      changeRate: value.posts?.trend?.changeRate ?? null,
      points: value.posts?.trend?.points ?? [],
      meta: `${formatCount(value.posts?.newInRange)} new in the selected range`,
    },
    {
      metric: 'submissions',
      label: 'Submissions',
      value: Number(submissions.total ?? 0),
      current: Number(submissions.newInRange ?? 0),
      changeRate: submissions.trend?.changeRate ?? null,
      points: submissions.trend?.points ?? [],
      meta: `${formatCount(submissions.newInRange)} new · ${successRateLabel.value} success rate`,
    },
  ]
})

// Hero chart dùng đúng metric đang chọn; fallback về Users nếu metric không còn tồn tại.
const activeMetric = computed(() => {
  const card = kpiCards.value.find((item) => item.metric === selectedMetric.value) ?? kpiCards.value[0]
  return { ...card, ...METRIC_COPY[card.metric] }
})

// Chỉ ghi đè số của sidebar khi response thống kê đã về; trước đó để sidebar dùng số đã lưu chung.
const sidebarCounts = computed(() => {
  const counts = {}
  if (statistics.value?.users?.total != null) counts.users = statistics.value.users.total
  if (statistics.value?.communities?.total != null) counts.communities = statistics.value.communities.total
  return counts
})

// Badge giữ chỉ số "new puzzles" trong khi donut vẫn là phân bố all-time.
const difficultyBadge = computed(
  () => `${formatCount(summary.value.puzzles?.newInRange)} new in range`,
)

// Format số theo en-US để dấu phẩy phân tách hàng nghìn thống nhất toàn trang.
function formatCount(value) {
  const count = Number(value)
  return (Number.isFinite(count) ? count : 0).toLocaleString('en-US')
}

async function loadStatistics(nextRange) {
  // Validate ở client trước để không gửi request chắc chắn sẽ lỗi.
  const validationMessage = validateStatisticsRange(nextRange)
  if (validationMessage) {
    // Không gọi API và không đụng vào dữ liệu đang hiển thị.
    filterError.value = validationMessage
    return
  }

  // Ghi nhớ range vừa thử để nút Retry dùng lại đúng range này.
  lastRequestedRange.value = { from: nextRange.from, to: nextRange.to }
  filterError.value = ''
  errorMessage.value = ''
  const token = ++requestId
  if (statistics.value) {
    isRefreshing.value = true
  } else {
    isInitialLoading.value = true
  }

  try {
    const result = await fetchAdminStatistics(nextRange)
    // Request cũ về sau request mới thì bỏ qua để không ghi đè dữ liệu đúng.
    if (token !== requestId) return

    statistics.value = result
    range.value = {
      from: result.range?.from ?? nextRange.from,
      to: result.range?.to ?? nextRange.to,
    }
    if (!filterError.value) {
      // Người dùng có thể vừa sửa ngày và submit lỗi; không ghi đè input đang nhập.
      draftFrom.value = range.value.from
      draftTo.value = range.value.to
    }
  } catch (error) {
    if (token !== requestId) return
    errorMessage.value = describeApiError(error).message
  } finally {
    if (token === requestId) {
      isInitialLoading.value = false
      isRefreshing.value = false
    }
  }
}

// Apply dùng ngày đang nhập, không dùng range của dữ liệu đã load.
function applyRange() {
  loadStatistics({ from: draftFrom.value, to: draftTo.value })
}

// Reset đưa cả input và dữ liệu về range mặc định 30 ngày.
function resetRange() {
  const defaults = defaultStatisticsRange()
  draftFrom.value = defaults.from
  draftTo.value = defaults.to
  loadStatistics(defaults)
}

// Refresh giữ nguyên range đang hiển thị.
function refreshStatistics() {
  loadStatistics({ ...range.value })
}

// Retry dùng range vừa thất bại, không quay về range thành công trước đó.
function retryStatistics() {
  loadStatistics({ ...lastRequestedRange.value })
}

// Tải lần đầu bằng range mặc định.
onMounted(() => loadStatistics({ ...range.value }))
</script>

<template>
  <AdminLayout :counts="sidebarCounts" load-counts>
    <AdminPageHeader
      title="Overview"
      description="A read-only view of users, communities, posts and puzzles across DevClimb."
    >
      <template #aside>
        <div v-if="statistics" class="range-summary" aria-live="polite">
          <span class="range-kicker">Showing</span>
          <strong>{{ rangeLabel }}</strong>
        </div>
      </template>
    </AdminPageHeader>

    <AdminMaintenanceCard />

    <!-- Bộ lọc chỉ ảnh hưởng newInRange và trend; total/breakdown vẫn là all-time. -->
    <form class="filters" aria-label="Statistics date range" @submit.prevent="applyRange">
      <!-- Dùng lịch tiếng Anh tự làm thay cho input date native (ngôn ngữ do trình duyệt quyết định). -->
      <AdminDateField
        id="statistics-from"
        v-model="draftFrom"
        label="From"
        describedby="statistics-filter-message"
        :invalid="filterInvalid"
      />
      <AdminDateField
        id="statistics-to"
        v-model="draftTo"
        label="To"
        describedby="statistics-filter-message"
        :invalid="filterInvalid"
      />
      <div class="filter-actions">
        <button class="btn p" type="submit" :disabled="isBusy">Apply</button>
        <button class="btn" type="button" :disabled="isBusy" @click="resetRange">Reset</button>
        <button class="btn" type="button" :disabled="isBusy" @click="refreshStatistics">
          {{ isRefreshing ? 'Refreshing...' : 'Refresh' }}
        </button>
      </div>
      <p v-if="filterError" id="statistics-filter-message" class="filter-message error" role="alert">
        {{ filterError }}
      </p>
      <p v-else id="statistics-filter-message" class="filter-message">
        Totals and breakdowns use all data. New counts and charts use the selected range.
      </p>
    </form>

    <div v-if="errorMessage && statistics" class="inline-error" role="alert">
      <span>{{ errorMessage }}</span>
      <button class="btn" type="button" @click="retryStatistics">Retry</button>
    </div>

    <!-- Chỉ vùng dữ liệu đổi trạng thái; header, filter và sidebar luôn giữ nguyên. -->
    <AdminOverviewSkeleton v-if="isInitialLoading" />

    <div v-else-if="errorMessage && !statistics" class="state error" role="alert">
      <h2>Statistics could not load</h2>
      <p>{{ errorMessage }}</p>
      <button class="btn p" type="button" @click="retryStatistics">Try again</button>
    </div>

    <div v-else-if="!hasAnyData" class="state empty" role="status">
      <h2>No platform data yet</h2>
      <p>When people join, create communities, post or solve puzzles, their totals appear here.</p>
      <button class="btn" type="button" @click="refreshStatistics">Refresh</button>
    </div>

    <div v-else class="dashboard">
      <!-- Bốn KPI chính; click một card để đổi metric của hero chart. -->
      <section class="kpi-grid" aria-label="Key totals">
        <OverviewKpiCard
          v-for="card in kpiCards"
          :key="card.metric"
          v-bind="card"
          :selected="selectedMetric === card.metric"
          @select="selectedMetric = $event"
        />
      </section>

      <OverviewTrendChart
        :title="activeMetric.title"
        :subtitle="activeMetric.subtitle"
        :points="activeMetric.points"
        :current="activeMetric.current"
        :change-rate="activeMetric.changeRate"
        :previous-days="rangeDays"
        :unit-singular="activeMetric.unitSingular"
        :unit-plural="activeMetric.unitPlural"
      />

      <!-- Hai donut giữ breakdown all-time; badge Difficulty giữ số puzzle mới trong range. -->
      <div class="donut-grid">
        <BreakdownChart
          title="Visibility"
          subtitle="All communities"
          badge="All time"
          compact
          :items="visibilityItems"
          :label-map="VISIBILITY_LABELS"
        />
        <BreakdownChart
          title="Difficulty"
          subtitle="All puzzles"
          :badge="difficultyBadge"
          compact
          :items="difficultyItems"
          :label-map="DIFFICULTY_LABELS"
        />
      </div>
    </div>
  </AdminLayout>
</template>

<style scoped>
.range-summary {
  display: grid;
  flex: none;
  gap: 2px;
  min-width: 220px;
  padding: var(--s-3) var(--s-4);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.range-summary strong {
  font-weight: 500;
  color: var(--tx);
}

.range-kicker {
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  gap: var(--s-3);
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.filter-actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
}

.filter-message {
  flex-basis: 100%;
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.filter-message.error {
  color: var(--bad);
}

.inline-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding: var(--s-3) var(--s-4);
  color: var(--bad);
  background: var(--s1);
  border: 1px solid var(--bad);
  border-radius: var(--r);
}

.dashboard {
  display: grid;
  gap: var(--s-5);
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--s-3);
}

.donut-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--s-3);
}

.state {
  display: grid;
  gap: var(--s-3);
  justify-items: center;
  padding: var(--s-7) var(--s-5);
  text-align: center;
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.state h2 {
  font: 500 var(--t-lg) var(--f-head);
  color: var(--tx);
}

.state.error {
  color: var(--bad);
}

@media (max-width: 980px) {
  .kpi-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .range-summary {
    min-width: 0;
  }

  .kpi-grid,
  .donut-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .filters > .date-field,
  .filter-actions {
    width: 100%;
  }

  .filter-actions .btn {
    flex: 1;
  }

  .inline-error {
    align-items: stretch;
    flex-direction: column;
  }
}
</style>
