<script setup>
import { computed, onMounted, ref } from 'vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import { fetchAdminStatistics } from '../../features/admin/adminStatisticsApi'
import {
  defaultStatisticsRange,
  formatStatisticsDate,
  validateStatisticsRange,
} from '../../features/admin/adminStatisticsDates'
import AdminDateField from '../../features/admin/components/AdminDateField.vue'
import BreakdownChart from '../../features/admin/components/BreakdownChart.vue'
import StatCard from '../../features/admin/components/StatCard.vue'

const VISIBILITY_LABELS = { PUBLIC: 'Public', PRIVATE: 'Private' }
const DIFFICULTY_LABELS = { EASY: 'Easy', MEDIUM: 'Medium', HARD: 'Hard' }

// Giá trị fallback để template không bị lỗi khi chưa có dữ liệu.
const EMPTY_STATISTICS = {
  range: null,
  users: { total: 0, newInRange: 0, active: 0, locked: 0 },
  communities: { total: 0, newInRange: 0, byVisibility: [] },
  posts: { total: 0, newInRange: 0 },
  puzzles: {
    total: 0,
    newInRange: 0,
    byDifficulty: [],
    submissions: { total: 0, successful: 0, successRate: 0 },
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
const visibilityItems = computed(() => summary.value.communities?.byVisibility ?? [])
const difficultyItems = computed(() => summary.value.puzzles?.byDifficulty ?? [])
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
  <UserNavbar />
  <main class="page">
    <header class="page-head">
      <div class="head-copy">
        <p class="eyebrow">Platform admin</p>
        <h1>Statistics</h1>
        <p class="lede">A read-only view of users, communities, posts and puzzles across DevClimb.</p>
      </div>
      <div v-if="statistics" class="range-summary" aria-live="polite">
        <span class="range-kicker">Showing</span>
        <strong>{{ rangeLabel }}</strong>
      </div>
    </header>

    <!-- Bộ lọc chỉ ảnh hưởng các chỉ số newInRange; total và chart vẫn là all-time. -->
    <form class="filters" @submit.prevent="applyRange">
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
        Totals and charts use all data. New counts use the selected range.
      </p>
    </form>

    <div v-if="errorMessage && statistics" class="inline-error" role="alert">
      <span>{{ errorMessage }}</span>
      <button class="btn" type="button" @click="retryStatistics">Retry</button>
    </div>

    <!-- Lần tải đầu hiển thị skeleton; lỗi/empty có trạng thái riêng bên dưới. -->
    <div
      v-if="isInitialLoading"
      class="skeleton-grid"
      aria-busy="true"
      aria-label="Loading platform statistics"
    >
      <div v-for="placeholder in 8" :key="placeholder" class="skeleton-card"></div>
    </div>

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
      <!-- Người dùng: tổng all-time, active/locked và số tài khoản mới trong range. -->
      <section class="section" aria-labelledby="users-heading">
        <div class="section-head">
          <div>
            <h2 id="users-heading">Users</h2>
            <p>Account totals and current account status.</p>
          </div>
          <span class="section-tag">All time</span>
        </div>
        <div class="stat-grid">
          <StatCard label="Total users" :value="formatCount(summary.users.total)" hint="All time" />
          <StatCard
            label="New users"
            :value="formatCount(summary.users.newInRange)"
            hint="In selected range"
            tone="accent"
          />
          <StatCard
            label="Active accounts"
            :value="formatCount(summary.users.active)"
            hint="user_isactive = true"
            tone="success"
          />
          <StatCard
            label="Locked accounts"
            :value="formatCount(summary.users.locked)"
            hint="user_isactive = false"
            tone="danger"
          />
        </div>
      </section>

      <!-- Cộng đồng: tổng all-time và biểu đồ visibility PUBLIC/PRIVATE. -->
      <section class="section" aria-labelledby="communities-heading">
        <div class="section-head">
          <div>
            <h2 id="communities-heading">Communities</h2>
            <p>Community totals and visibility across the whole platform.</p>
          </div>
          <span class="section-tag">All time</span>
        </div>
        <div class="split">
          <div class="stat-grid two">
            <StatCard
              label="Total communities"
              :value="formatCount(summary.communities.total)"
              hint="All time"
            />
            <StatCard
              label="New communities"
              :value="formatCount(summary.communities.newInRange)"
              hint="In selected range"
              tone="accent"
            />
          </div>
          <BreakdownChart
            title="Visibility"
            subtitle="All communities"
            :items="visibilityItems"
            :label-map="VISIBILITY_LABELS"
          />
        </div>
      </section>

      <!-- Bài viết: chỉ tính bài top-level trong community, không tính comment. -->
      <section class="section" aria-labelledby="posts-heading">
        <div class="section-head">
          <div>
            <h2 id="posts-heading">Posts</h2>
            <p>Top-level community posts. Comments and puzzle discussions are excluded.</p>
          </div>
          <span class="section-tag">All time</span>
        </div>
        <div class="stat-grid two">
          <StatCard label="Total posts" :value="formatCount(summary.posts.total)" hint="All time" />
          <StatCard
            label="New posts"
            :value="formatCount(summary.posts.newInRange)"
            hint="In selected range"
            tone="accent"
          />
        </div>
      </section>

      <!-- Puzzle + submission: tổng all-time, phân bố độ khó và success rate. -->
      <section class="section" aria-labelledby="puzzles-heading">
        <div class="section-head">
          <div>
            <h2 id="puzzles-heading">Puzzles and submissions</h2>
            <p>Puzzle totals, difficulty mix and attempt-based success rate.</p>
          </div>
          <span class="section-tag">All time</span>
        </div>
        <div class="split">
          <div class="stat-grid two">
            <StatCard label="Total puzzles" :value="formatCount(summary.puzzles.total)" hint="All time" />
            <StatCard
              label="New puzzles"
              :value="formatCount(summary.puzzles.newInRange)"
              hint="In selected range"
              tone="accent"
            />
            <StatCard
              label="Total submissions"
              :value="formatCount(summary.puzzles.submissions.total)"
              hint="All attempts"
            />
            <StatCard
              label="Successful submissions"
              :value="formatCount(summary.puzzles.submissions.successful)"
              hint="Accepted attempts"
              tone="success"
            />
            <StatCard
              label="Success rate"
              :value="successRateLabel"
              hint="Successful / total"
              tone="warning"
            />
          </div>
          <BreakdownChart
            title="Difficulty"
            subtitle="All puzzles"
            :items="difficultyItems"
            :label-map="DIFFICULTY_LABELS"
          />
        </div>
      </section>
    </div>
  </main>
</template>

<style scoped>
.page {
  max-width: 1120px;
  margin: 0 auto;
  padding: var(--s-6) var(--s-5) var(--s-8);
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--s-5);
  margin-bottom: var(--s-5);
}

.eyebrow {
  margin-bottom: var(--s-2);
  font: 500 var(--t-xs) var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--ac);
}

h1 {
  font: 600 26px / 1.2 var(--f-head);
  letter-spacing: -0.025em;
}

.lede {
  max-width: 58ch;
  margin-top: var(--s-2);
  color: var(--tx2);
}

.range-summary {
  display: grid;
  flex: none;
  gap: 2px;
  min-width: 220px;
  padding: var(--s-3) var(--s-4);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line2);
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
  margin-bottom: var(--s-2);
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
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
  margin: var(--s-3) 0;
  padding: var(--s-3) var(--s-4);
  color: var(--bad);
  background: var(--s1);
  border: 1px solid var(--bad);
  border-radius: var(--r);
}

.dashboard {
  display: grid;
  gap: var(--s-5);
  margin-top: var(--s-5);
}

.section {
  display: grid;
  gap: var(--s-3);
}

.section-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--s-3);
  padding-bottom: var(--s-2);
  border-bottom: 1px solid var(--line);
}

.section-head h2 {
  font: 500 var(--t-lg) / 1.2 var(--f-head);
  letter-spacing: -0.02em;
}

.section-head p {
  margin-top: 2px;
  font-size: var(--t-sm);
  color: var(--tx2);
}

.section-tag {
  flex: none;
  font: 400 var(--t-xs) var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: var(--s-3);
}

.stat-grid.two {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.split {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: var(--s-3);
  align-items: stretch;
}

.skeleton-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  gap: var(--s-3);
  margin-top: var(--s-5);
}

.skeleton-card {
  height: 112px;
  background: var(--s2);
  border-radius: var(--r);
  animation: skeleton-pulse 1.2s ease-in-out infinite alternate;
}

.state {
  display: grid;
  gap: var(--s-3);
  justify-items: center;
  margin-top: var(--s-5);
  padding: var(--s-7) var(--s-5);
  text-align: center;
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.state h2 {
  font: 500 var(--t-lg) var(--f-head);
  color: var(--tx);
}

.state.error {
  color: var(--bad);
}

@keyframes skeleton-pulse {
  from {
    opacity: 0.65;
  }

  to {
    opacity: 1;
  }
}

@media (max-width: 900px) {
  .split {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 640px) {
  .page {
    padding-inline: var(--s-4);
  }

  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .range-summary {
    min-width: 0;
  }

  .stat-grid.two {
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

@media (prefers-reduced-motion: reduce) {
  .skeleton-card {
    animation: none;
  }
}
</style>
