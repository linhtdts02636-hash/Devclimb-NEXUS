<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ContestCard from './ContestCard.vue'
import { fetchContests } from '../contestApi'
import { toContestCard } from '../contestMapper'

const PAGE_SIZE = 6

const contestTrack = ref(null)
const contestEnd = ref(null)
const contests = ref([])
const loading = ref(true)
const loadingMore = ref(false)
const hasMore = ref(false)
const page = ref(0)
const now = ref(Date.now())

let endObserver = null
let countdownTimer = null

const contestCards = computed(() => contests.value.map((contest) => toContestCard(contest, now.value)))

// Tải trang cuộc thi đầu tiên cho carousel.
async function loadInitialContests() {
  loading.value = true
  page.value = 0
  try {
    const data = await fetchContests({ page: 0, size: PAGE_SIZE })
    contests.value = Array.isArray(data?.contests) ? data.contests : []
    hasMore.value = Boolean(data?.hasMore)
  } catch {
    contests.value = []
    hasMore.value = false
  } finally {
    loading.value = false
  }
}

// Nạp thêm cuộc thi khi người dùng cuộn ngang tới cuối danh sách.
async function loadMoreContests() {
  if (!hasMore.value || loadingMore.value || loading.value) return
  loadingMore.value = true
  const nextPage = page.value + 1
  try {
    const data = await fetchContests({ page: nextPage, size: PAGE_SIZE })
    const nextItems = Array.isArray(data?.contests) ? data.contests : []
    contests.value = [...contests.value, ...nextItems]
    hasMore.value = Boolean(data?.hasMore)
    page.value = nextPage
  } catch {
    // Giữ nguyên các cuộc thi đã tải nếu trang kế tiếp gặp lỗi tạm thời.
  } finally {
    loadingMore.value = false
    observeEnd()
  }
}

function observeEnd() {
  endObserver?.disconnect()
  if (contestEnd.value && contestTrack.value && hasMore.value) {
    endObserver?.observe(contestEnd.value)
  }
}

function scrollContests(direction) {
  const track = contestTrack.value
  if (!track) return

  const card = track.querySelector('.challenge-card')
  const gap = Number.parseFloat(getComputedStyle(track).columnGap) || 0
  const distance = (card?.getBoundingClientRect().width ?? track.clientWidth) + gap

  track.scrollBy({ left: direction * distance, behavior: 'smooth' })
}

watch(contestEnd, observeEnd)

onMounted(() => {
  // Cập nhật đồng hồ đếm ngược mỗi giây cho các thẻ cuộc thi trong carousel.
  countdownTimer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
  endObserver = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) loadMoreContests()
    },
    { root: contestTrack.value, rootMargin: '0px 240px 0px 0px' },
  )
  loadInitialContests()
})

onBeforeUnmount(() => {
  if (countdownTimer) window.clearInterval(countdownTimer)
  endObserver?.disconnect()
})
</script>

<template>
  <div v-if="loading || contestCards.length > 0" class="contest-carousel">
    <button
      v-if="!loading && contestCards.length > 0"
      class="carousel-arrow prev"
      type="button"
      aria-label="Previous contests"
      @click="scrollContests(-1)"
    >
      <svg class="ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
    </button>
    <section
      ref="contestTrack"
      class="top-cards"
      :aria-busy="loading"
      :aria-label="loading ? 'Loading contests' : 'Contests'"
    >
      <!-- Trạng thái Skeleton Shimmer khi đang tải (đồng bộ với ContestCatalog) -->
      <template v-if="loading && contestCards.length === 0">
        <div v-for="n in 3" :key="`skeleton-${n}`" class="skeleton-card" aria-hidden="true">
          <div class="skeleton-hero"></div>
          <div class="skeleton-foot"></div>
        </div>
      </template>
      <template v-else>
        <ContestCard
          v-for="contest in contestCards"
          :key="contest.id"
          v-bind="contest"
        />
        <div v-if="loadingMore" class="skeleton-card" aria-hidden="true">
          <div class="skeleton-hero"></div>
          <div class="skeleton-foot"></div>
        </div>
      </template>
      <div
        v-if="hasMore && !loading"
        ref="contestEnd"
        class="contest-end"
        aria-hidden="true"
      ></div>
    </section>
    <button
      v-if="!loading && contestCards.length > 0"
      class="carousel-arrow next"
      type="button"
      aria-label="Next contests"
      @click="scrollContests(1)"
    >
      <svg class="ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m9 6 6 6-6 6" /></svg>
    </button>
  </div>
</template>

<style scoped>
.contest-carousel {
  position: relative;
}

.carousel-arrow {
  position: absolute;
  top: 50%;
  z-index: 2;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  padding: 0;
  transform: translateY(-50%);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 50%;
  color: var(--tx2);
  transition: background 0.15s var(--ease), color 0.15s var(--ease);
}

.carousel-arrow:hover {
  background: var(--s3);
  color: var(--tx);
}

.carousel-arrow.prev {
  left: -16px;
}

.carousel-arrow.next {
  right: -16px;
}

.carousel-arrow .ic {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.top-cards {
  display: flex;
  gap: var(--s-4);
  overflow-x: auto;
  padding-bottom: 2px;
  scrollbar-width: none;
}

.top-cards::-webkit-scrollbar {
  display: none;
}

.contest-end {
  flex: 0 0 1px;
  width: 1px;
}

/* Thẻ Skeleton Shimmer khi đang tải (đồng bộ với ContestCatalog) */
.skeleton-card {
  flex: 0 0 420px;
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

@media (max-width: 640px) {
  .skeleton-card {
    flex-basis: 320px;
    height: 180px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .skeleton-hero {
    animation: none;
  }
}
</style>
