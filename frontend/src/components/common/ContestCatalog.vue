<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ContestCard from '../../features/contest/components/ContestCard.vue'
import { toContestCard } from '../../features/contest/contestMapper'

const props = defineProps({
  items: { type: Array, default: () => [] },
  columns: { type: Number, default: 1 },
  loading: { type: Boolean, default: false },
  error: { type: String, default: '' },
  placeholder: { type: String, default: 'Search contests...' },
  emptyText: { type: String, default: 'No contests hosted by this community yet.' },
  // Bật phân trang phía client theo định dạng footer của PuzzleCatalog
  paginated: { type: Boolean, default: false },
  defaultPageSize: { type: Number, default: 10 },
  // Tên cộng đồng mà người xem được phép chỉnh sửa cuộc thi; rỗng thì ẩn nút Edit
  editableCommunityName: { type: String, default: '' },
})

const emit = defineEmits(['retry'])

const searchQuery = ref('')
const page = ref(0)
const pageSize = ref(props.defaultPageSize)
const now = ref(Date.now())
let timer = null

onMounted(() => {
  // Bộ đếm thời gian cập nhật mỗi giây để đồng hồ countdown luôn chính xác
  timer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
})

// Lọc các cuộc thi theo từ khóa tìm kiếm (tiêu đề hoặc mô tả)
const displayedContests = computed(() => {
  const list = Array.isArray(props.items) ? props.items : []
  const query = searchQuery.value.trim().toLowerCase()

  const filtered = query
    ? list.filter((contest) => {
        const title = (contest.title || '').toLowerCase()
        const content = (contest.content || contest.description || '').toLowerCase()
        return title.includes(query) || content.includes(query)
      })
    : list

  return filtered.map((contest) => toContestCard(contest, now.value))
})

watch(searchQuery, () => {
  page.value = 0
})

const totalPages = computed(() => Math.max(1, Math.ceil(displayedContests.value.length / pageSize.value)))

const visibleContests = computed(() => {
  if (!props.paginated) return displayedContests.value
  const start = page.value * pageSize.value
  return displayedContests.value.slice(start, start + pageSize.value)
})

const rangeStart = computed(() => (visibleContests.value.length ? page.value * pageSize.value + 1 : 0))
const rangeEnd = computed(() => page.value * pageSize.value + visibleContests.value.length)

function onPageSizeChange() {
  page.value = 0
}

function goToPage(target) {
  if (target < 0 || target >= totalPages.value) return
  page.value = target
}
</script>

<template>
  <div class="contest-catalog">
    <!-- Thanh công cụ tìm kiếm chuẩn theo DESIGN.md -->
    <section class="toolbar" aria-label="Filter contests">
      <div class="toolbar-row">
        <div class="search">
          <svg class="search-icon" viewBox="0 0 24 24" aria-hidden="true">
            <circle cx="11" cy="11" r="7" />
            <path d="m20 20-3.5-3.5" />
          </svg>
          <input
            v-model="searchQuery"
            type="search"
            autocomplete="off"
            spellcheck="false"
            aria-label="Search contests"
            :placeholder="placeholder"
          />
          <button
            v-if="searchQuery"
            class="clear-btn"
            type="button"
            aria-label="Clear search"
            @click="searchQuery = ''"
          >
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="m6 6 12 12M18 6 6 18" />
            </svg>
          </button>
        </div>
      </div>
    </section>

    <section class="table-card" aria-label="Contest list" :aria-busy="loading">
      <!-- Trạng thái lỗi tải dữ liệu -->
      <div v-if="error" class="empty" role="alert">
        <p>{{ error }}</p>
        <button class="action-btn" type="button" @click="emit('retry')">Try again</button>
      </div>

      <!-- Trạng thái Skeleton Shimmer (tuân thủ DESIGN.md: dùng shimmer thay vì spinner) -->
      <div
        v-else-if="loading && (!items || items.length === 0)"
        class="contest-grid"
        :class="`cols-${columns}`"
        aria-busy="true"
        aria-label="Loading contests"
      >
        <div v-for="n in (columns > 1 ? 4 : 3)" :key="n" class="skeleton-card">
          <div class="skeleton-hero"></div>
          <div class="skeleton-foot"></div>
        </div>
      </div>

      <!-- Trạng thái rỗng: cộng đồng chưa có cuộc thi nào -->
      <div v-else-if="!items || items.length === 0" class="empty">
        <p>{{ emptyText }}</p>
      </div>

      <!-- Trạng thái rỗng: tìm kiếm không khớp kết quả nào -->
      <div v-else-if="displayedContests.length === 0" class="empty">
        <p>No contests match "{{ searchQuery }}".</p>
        <button class="action-btn" type="button" @click="searchQuery = ''">Clear search</button>
      </div>

      <!-- Lưới hiển thị danh sách thẻ cuộc thi -->
      <div
        v-else
        class="contest-grid"
        :class="[`cols-${columns}`, { 'is-loading': loading }]"
      >
        <ContestCard
          v-for="contest in visibleContests"
          :key="contest.id"
          v-bind="contest"
          :edit-to="editableCommunityName ? `/community/${editableCommunityName}/contests/${contest.id}/edit` : ''"
        />
      </div>

      <slot name="footer" />

      <div v-if="paginated" class="table-foot">
        <div class="foot-left">
          <span v-if="visibleContests.length">
            Showing <strong>{{ rangeStart }}–{{ rangeEnd }}</strong> contests
          </span>
          <span v-else>No contests</span>
          <span class="dot">•</span>
          <label class="rows-control">
            Rows:
            <select v-model.number="pageSize" aria-label="Contests per page" @change="onPageSizeChange">
              <option :value="10">10 / page</option>
              <option :value="30">30 / page</option>
              <option :value="50">50 / page</option>
            </select>
          </label>
        </div>

        <nav class="pager" aria-label="Contest page navigation">
          <button
            class="page-btn"
            type="button"
            aria-label="Previous page"
            :disabled="page === 0 || loading"
            @click="goToPage(page - 1)"
          >
            <svg class="pager-ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
          </button>
          <span class="page-status">Page {{ page + 1 }}</span>
          <button
            class="page-btn"
            type="button"
            aria-label="Next page"
            :disabled="page + 1 >= totalPages || loading"
            @click="goToPage(page + 1)"
          >
            <svg class="pager-ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m9 6 6 6-6 6" /></svg>
          </button>
        </nav>
      </div>
    </section>
  </div>
</template>

<style scoped>
.contest-catalog {
  display: flex;
  flex-direction: column;
  gap: var(--s-4);
  width: 100%;
}

/* Thanh công cụ tìm kiếm */
.toolbar {
  display: flex;
  flex-direction: column;
  gap: var(--s-3);
  padding: var(--s-3);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.toolbar-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
}

.search {
  position: relative;
  display: flex;
  flex: 1 1 280px;
  align-items: center;
  max-width: 560px;
}

.search-icon {
  position: absolute;
  left: 10px;
  width: 16px;
  height: 16px;
  fill: none;
  stroke: var(--tx2);
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
  pointer-events: none;
}

.search input {
  width: 100%;
  height: 34px;
  padding: 0 34px;
  background: var(--s2);
  border: 1px solid var(--line);
  border-radius: 8px;
  outline: none;
  font: 400 13px var(--f-head);
  color: var(--tx);
  transition: border-color 0.15s var(--ease), box-shadow 0.15s var(--ease);
}

.search input::placeholder {
  color: var(--tx2);
}

.search input:focus {
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.search input::-webkit-search-cancel-button {
  display: none;
}

.toolbar-controls {
  display: flex;
  align-items: center;
  gap: var(--s-2);
}

.create-contest-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 14px;
  background: var(--ac);
  border: 1px solid transparent;
  border-radius: var(--r-sm);
  color: var(--ac-ink);
  font: 500 13px/1 var(--f-head);
  text-decoration: none;
  white-space: nowrap;
  transition: filter 0.15s var(--ease), transform 0.12s var(--ease);
}

.create-contest-btn:hover {
  filter: brightness(1.08);
}

.create-contest-btn:active {
  transform: translateY(1px);
}

.create-contest-btn svg {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.clear-btn {
  position: absolute;
  right: 8px;
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  background: transparent;
  border: none;
  border-radius: 4px;
  color: var(--tx2);
  cursor: pointer;
}

.clear-btn svg {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
}

.clear-btn:hover {
  color: var(--tx);
}

/* Bố cục lưới thẻ cuộc thi (giống PuzzleCatalog.vue) */
.table-card {
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.contest-grid {
  display: grid;
  gap: var(--s-4);
  width: 100%;
  padding: var(--s-4);
}

.contest-grid.cols-1 {
  grid-template-columns: 1fr;
}

.contest-grid.cols-2 {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.contest-grid.is-loading {
  opacity: 0.55;
}

@media (max-width: 760px) {
  .contest-grid.cols-2 {
    grid-template-columns: 1fr;
  }
}

/* Thẻ Skeleton Shimmer khi đang tải */
.skeleton-card {
  height: 195px;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.skeleton-hero {
  flex: 1;
  background: linear-gradient(90deg, var(--s2) 25%, var(--s3) 50%, var(--s2) 75%);
  background-size: 200% 100%;
  animation: shimmer 1.5s infinite;
}

.skeleton-foot {
  height: 48px;
  border-top: 1px solid var(--line);
  background: var(--s1);
}

@keyframes shimmer {
  0% {
    background-position: 200% 0;
  }
  100% {
    background-position: -200% 0;
  }
}

/* Trạng thái rỗng / lỗi chuẩn theo DESIGN.md: điềm tĩnh, không emoji */
.empty {
  padding: var(--s-7) var(--s-4);
  text-align: center;
  color: var(--tx2);
  font: 400 14px var(--f-head);
}

.empty p {
  margin: 0 0 var(--s-3);
}

.action-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 30px;
  padding: 0 14px;
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  color: var(--tx);
  font: 500 12px var(--f-head);
  cursor: pointer;
  transition: background 0.15s var(--ease), border-color 0.15s var(--ease), transform 0.12s var(--ease);
}

.action-btn:hover {
  background: var(--s3);
}

.action-btn:active {
  transform: translateY(1px);
}

.table-foot {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding: var(--s-3) var(--s-4);
  background: color-mix(in srgb, var(--s2) 70%, transparent);
  border-top: 1px solid var(--line2);
  font: 400 12px var(--f-head);
  color: var(--tx2);
}

.foot-left {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--s-2);
}

.foot-left strong {
  font-weight: 500;
  color: var(--tx);
}

.rows-control {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
}

.rows-control select {
  padding: 2px 6px;
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: 5px;
  font: 400 11px var(--f-head);
  color: var(--tx);
  outline: none;
}

.rows-control select:focus {
  border-color: var(--ac);
}

.pager {
  display: flex;
  align-items: center;
  gap: 4px;
}

.page-status {
  padding: 0 6px;
  color: var(--tx);
  font: 500 12px var(--f-head);
}

.page-btn {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: 7px;
  font: 500 12px var(--f-head);
  color: var(--tx2);
  transition: background 0.15s var(--ease), color 0.15s var(--ease);
}

.page-btn:hover:not(:disabled) {
  background: var(--s3);
  color: var(--tx);
}

.page-btn:disabled {
  opacity: 0.4;
}

.pager-ic {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.75;
  stroke-linecap: round;
  stroke-linejoin: round;
}
</style>
