<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SiteFooter from '../../components/layouts/SiteFooter.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import ContestCard from '../../features/contest/components/ContestCard.vue'
import { fetchContests } from '../../features/contest/contestApi'
import { toContestCard } from '../../features/contest/contestMapper'

const PAGE_SIZE = 12

const route = useRoute()
const router = useRouter()

// Địa chỉ trang giữ bộ lọc (?q=) để ô tìm trên navbar, link chia sẻ và nút Back dùng chung một nguồn.
const query = computed(() => (typeof route.query.q === 'string' ? route.query.q : ''))

const contests = ref([])
const hasMore = ref(false)
const nextPage = ref(0)
const isLoading = ref(true)
const isLoadingMore = ref(false)
const errorMessage = ref('')
const now = ref(Date.now())

let requestNumber = 0
let countdownTimer = null

const cards = computed(() => contests.value.map((contest) => toContestCard(contest, now.value)))

async function loadFirstPage() {
  const currentRequest = ++requestNumber
  isLoading.value = true
  errorMessage.value = ''
  try {
    const data = await fetchContests({ query: query.value, page: 0, size: PAGE_SIZE })
    if (currentRequest !== requestNumber) return
    contests.value = Array.isArray(data?.contests) ? data.contests : []
    hasMore.value = Boolean(data?.hasMore)
    nextPage.value = 1
  } catch {
    if (currentRequest === requestNumber) errorMessage.value = 'Could not load contests. Try again.'
  } finally {
    if (currentRequest === requestNumber) isLoading.value = false
  }
}

async function loadMore() {
  const currentRequest = requestNumber
  isLoadingMore.value = true
  try {
    const data = await fetchContests({ query: query.value, page: nextPage.value, size: PAGE_SIZE })
    if (currentRequest !== requestNumber) return
    contests.value = [...contests.value, ...(Array.isArray(data?.contests) ? data.contests : [])]
    hasMore.value = Boolean(data?.hasMore)
    nextPage.value += 1
  } catch {
    // Giữ các cuộc thi đã tải; người dùng bấm Load more lại được.
  } finally {
    isLoadingMore.value = false
  }
}

function clearFilter() {
  router.replace({ query: {} })
}

watch(() => route.fullPath, () => {
  if (route.path !== '/contests') return
  loadFirstPage()
})

onMounted(() => {
  loadFirstPage()
  // Đồng hồ đếm ngược trên thẻ cuộc thi cập nhật mỗi giây.
  countdownTimer = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  window.clearInterval(countdownTimer)
})
</script>

<template>
  <div class="page">
    <UserNavbar />
    <main class="rail content">
      <div class="bar">
        <h1>
          {{ query ? 'Search results' : 'Contests' }}
          <span v-if="query" class="query">“{{ query }}”</span>
        </h1>
      </div>

      <ul v-if="isLoading" class="grid" aria-busy="true" aria-label="Loading contests">
        <li v-for="placeholder in 6" :key="placeholder" class="skeleton"></li>
      </ul>

      <p v-else-if="errorMessage" class="state error" role="alert">{{ errorMessage }}</p>

      <div v-else-if="!cards.length" class="state">
        <h2>{{ query ? 'No contest matches' : 'No contests yet' }}</h2>
        <p v-if="query">Try a shorter name.</p>
        <button v-if="query" type="button" class="btn" @click="clearFilter">Clear filter</button>
      </div>

      <template v-else>
        <ul class="grid">
          <li v-for="card in cards" :key="card.id"><ContestCard v-bind="card" /></li>
        </ul>
        <div v-if="hasMore" class="more">
          <button type="button" class="btn" :disabled="isLoadingMore" @click="loadMore">{{ isLoadingMore ? 'Loading…' : 'Load more' }}</button>
        </div>
      </template>
    </main>
    <SiteFooter />
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  min-height: 100svh;
  background: var(--bg);
}

.rail {
  width: 100%;
  max-width: var(--rail);
  margin-inline: auto;
}

.content {
  flex: 1;
  padding: var(--s-5) var(--s-6) var(--s-8);
}

.bar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--s-4);
}

h1 {
  font: 600 var(--t-lg) var(--f-head);
}

.query {
  margin-left: var(--s-2);
  font: 400 var(--t-sm) var(--f-mono);
  color: var(--tx2);
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(min(100%, 340px), 1fr));
  gap: var(--s-4);
  margin: 0;
  padding: 0;
  list-style: none;
}

/* Thẻ cuộc thi có flex-basis cố định cho carousel; trong lưới phải để thẻ giãn theo ô. */
.grid :deep(.challenge-card) {
  flex-basis: auto;
  height: 100%;
}

.skeleton {
  height: 195px;
  background: var(--s2);
  border-radius: var(--r);
  animation: pulse 1.2s ease-in-out infinite alternate;
}

@keyframes pulse {
  to {
    background: var(--s3);
  }
}

.more {
  display: flex;
  justify-content: center;
  margin-top: var(--s-5);
}

.state {
  display: grid;
  gap: var(--s-3);
  justify-items: center;
  padding: var(--s-7) var(--s-5);
  color: var(--tx2);
  text-align: center;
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

.btn {
  white-space: nowrap;
}

@media (max-width: 720px) {
  .content {
    padding: var(--s-4) var(--s-4) var(--s-7);
  }

  .filter {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .skeleton {
    animation: none;
  }
}
</style>
