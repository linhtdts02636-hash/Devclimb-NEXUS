<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SortSelect from '../../components/common/SortSelect.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import { exploreCommunities, joinCommunity } from '../../features/community/communityApi'
import { fetchCommunityTags } from '../../features/community/communityTagApi'
import ExploreCommunityCard from '../../features/community/components/ExploreCommunityCard.vue'
import ExploreHeroGrid from '../../features/community/components/ExploreHeroGrid.vue'
import ExploreTagDialog from '../../features/community/components/ExploreTagDialog.vue'

const PAGE_SIZE = 12
const TOP_TAG_COUNT = 8
const NOTICE_DURATION = 2500
const SORT_OPTIONS = [
  { value: 'members', label: 'Most members' },
  { value: 'newest', label: 'Newest' },
  { value: 'name', label: 'Name A to Z' },
]

const route = useRoute()
const router = useRouter()

// Địa chỉ trang là nguồn sự thật của bộ lọc: ?q=...&ctag=a,b&sort=newest. Nhờ vậy gửi link, tải lại trang
// và nút Back đều giữ nguyên bộ lọc, và ô tìm trên navbar sau này chỉ cần điều hướng tới đây kèm ?q.
const query = computed(() => (typeof route.query.q === 'string' ? route.query.q : ''))
// ?ctag=a&ctag=b: vue-router trả mảng khi lặp tham số, chuỗi khi chỉ có một.
const tags = computed(() => [route.query.ctag ?? []].flat().filter((tag) => typeof tag === 'string' && tag))
const sort = computed(() => (SORT_OPTIONS.some((option) => option.value === route.query.sort) ? route.query.sort : 'members'))

const items = ref([])
const total = ref(0)
const hasMore = ref(false)
const nextPage = ref(0)
const isLoading = ref(true)
const isLoadingMore = ref(false)
const errorMessage = ref('')
const topTags = ref([])
const isTagDialogOpen = ref(false)
const joiningName = ref('')
const notice = ref('')

let requestNumber = 0
let noticeTimer = null

const barTags = computed(() => {
  const names = topTags.value.map((tag) => tag.name)
  // Tag đang chọn luôn hiện trên thanh dù nằm ngoài top, để người dùng không mất ngữ cảnh.
  tags.value.forEach((name) => {
    if (!names.includes(name)) names.push(name)
  })
  return names
})

const heading = computed(() => {
  if (query.value) return 'Search results'
  return tags.value.length ? tags.value.join(' + ') : 'Popular communities'
})

function updateFilters(changes) {
  const merged = { q: query.value, ctag: tags.value, sort: sort.value, ...changes }
  const nextQuery = {}
  if (merged.q) nextQuery.q = merged.q
  if (merged.ctag.length) nextQuery.ctag = merged.ctag
  if (merged.sort !== 'members') nextQuery.sort = merged.sort
  router.replace({ query: nextQuery })
}

function toggleTag(name) {
  const next = tags.value.includes(name) ? tags.value.filter((tag) => tag !== name) : [...tags.value, name]
  updateFilters({ ctag: next })
}

function clearTags() {
  updateFilters({ ctag: [] })
}

function clearFilters() {
  router.replace({ query: {} })
}

async function loadFirstPage() {
  const currentRequest = ++requestNumber
  isLoading.value = true
  errorMessage.value = ''
  try {
    const result = await exploreCommunities({ query: query.value, tags: tags.value, sort: sort.value, page: 0, size: PAGE_SIZE })
    if (currentRequest !== requestNumber) return
    items.value = result.items
    total.value = result.total
    hasMore.value = result.hasMore
    nextPage.value = 1
  } catch (error) {
    if (currentRequest === requestNumber) errorMessage.value = describeApiError(error).message
  } finally {
    if (currentRequest === requestNumber) isLoading.value = false
  }
}

async function loadMore() {
  const currentRequest = requestNumber
  isLoadingMore.value = true
  try {
    const result = await exploreCommunities({ query: query.value, tags: tags.value, sort: sort.value, page: nextPage.value, size: PAGE_SIZE })
    // Bộ lọc đổi trong lúc chờ thì bỏ kết quả cũ, tránh nối trang của bộ lọc khác vào danh sách mới.
    if (currentRequest !== requestNumber) return
    items.value = [...items.value, ...result.items]
    hasMore.value = result.hasMore
    nextPage.value += 1
  } catch (error) {
    showNotice(describeApiError(error).message)
  } finally {
    isLoadingMore.value = false
  }
}

async function loadTopTags() {
  try {
    const result = await fetchCommunityTags()
    topTags.value = result.filter((tag) => tag.communityCount > 0).slice(0, TOP_TAG_COUNT)
  } catch {
    // Thanh tag chỉ là lối tắt: lỗi ở đây không chặn danh sách, người dùng vẫn mở được hộp "More tags".
  }
}

async function join(community) {
  joiningName.value = community.name
  try {
    const joined = await joinCommunity(community.name)
    const index = items.value.findIndex((item) => item.id === community.id)
    if (index !== -1) items.value[index] = { ...items.value[index], isMember: true, memberCount: joined.memberCount }
    showNotice(`Joined ${community.name}`)
  } catch (error) {
    showNotice(describeApiError(error).message)
  } finally {
    joiningName.value = ''
  }
}

function showNotice(message) {
  notice.value = message
  window.clearTimeout(noticeTimer)
  noticeTimer = window.setTimeout(() => {
    notice.value = ''
  }, NOTICE_DURATION)
}

// Bộ lọc đổi từ bất kỳ nguồn nào (gõ, bấm tag, nút Back, ô tìm navbar) đều qua đây.
watch(() => route.fullPath, () => {
  if (route.path !== '/explore/communities') return
  loadFirstPage()
})

onMounted(() => {
  loadFirstPage()
  loadTopTags()
})

onBeforeUnmount(() => {
  window.clearTimeout(noticeTimer)
})
</script>

<template>
  <UserNavbar />
  <header class="rail hero-rail">
    <ExploreHeroGrid>
      <h1>Find your community</h1>
      <p class="lead">From algorithms to frontend, there is a place for the problems you like.</p>
    </ExploreHeroGrid>
  </header>

  <nav class="categories" aria-label="Categories">
    <div class="rail category-row">
      <button type="button" class="category" :aria-pressed="!tags.length" @click="clearTags">All</button>
      <button v-for="name in barTags" :key="name" type="button" class="category" :aria-pressed="tags.includes(name)" @click="toggleTag(name)">
        {{ name }}
      </button>
      <button type="button" class="more-tags" @click="isTagDialogOpen = true">More tags</button>
    </div>
  </nav>

  <main class="rail page">
    <div class="bar">
      <h2>
        {{ heading }}
        <span v-if="!isLoading && !errorMessage" class="count">{{ total }} {{ total === 1 ? 'result' : 'results' }}</span>
      </h2>
      <div class="bar-controls">
        <SortSelect :model-value="sort" :options="SORT_OPTIONS" label="Sort communities" @update:model-value="updateFilters({ sort: $event })" />
        <RouterLink class="btn p create" to="/communities/new">Create community</RouterLink>
      </div>
    </div>

    <ul v-if="isLoading" class="grid" aria-busy="true" aria-label="Loading communities">
      <li v-for="placeholder in 8" :key="placeholder" class="skeleton"></li>
    </ul>

    <p v-else-if="errorMessage" class="state error" role="alert">{{ errorMessage }}</p>

    <div v-else-if="!items.length" class="state">
      <h2>No community matches</h2>
      <p>Try another tag or a shorter search.</p>
      <button type="button" class="btn" @click="clearFilters">Clear filters</button>
    </div>

    <template v-else>
      <ul class="grid">
        <li v-for="community in items" :key="community.id">
          <ExploreCommunityCard :community="community" :is-joining="joiningName === community.name" @join="join" />
        </li>
      </ul>
      <div v-if="hasMore" class="more">
        <button type="button" class="btn" :disabled="isLoadingMore" @click="loadMore">{{ isLoadingMore ? 'Loading…' : 'Load more' }}</button>
      </div>
    </template>
  </main>

  <ExploreTagDialog :open="isTagDialogOpen" :selected="tags" @toggle="toggleTag" @clear="clearTags" @close="isTagDialogOpen = false" />
  <Transition name="notice">
    <div v-if="notice" class="notice" role="status">{{ notice }}</div>
  </Transition>
</template>

<style scoped>
.rail {
  max-width: var(--rail);
  padding-inline: var(--s-6);
  margin-inline: auto;
  border-inline: 1px solid var(--line);
}

.hero-rail {
  padding-inline: 0;
}

h1 {
  font: 600 clamp(28px, 3.6vw, 42px) / 1.1 var(--f-head);
  letter-spacing: -0.03em;
}

.lead {
  margin-top: var(--s-2);
  color: var(--tx2);
}

.categories {
  position: sticky;
  top: 69px;
  z-index: 30;
  background: color-mix(in srgb, var(--bg) 92%, transparent);
  /* Đường trên đã là viền dưới của hàng ô cuối trong hero; thêm border-top sẽ thành hai đường đè nhau. */
  border-bottom: 1px solid var(--line);
  backdrop-filter: blur(8px);
}

.category-row {
  display: flex;
  gap: var(--s-1);
  align-items: center;
  overflow-x: auto;
  scrollbar-width: none;
}

.category {
  position: relative;
  flex: none;
  height: 46px;
  padding: 0 var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
  white-space: nowrap;
}

.category:hover {
  color: var(--tx);
}

.category[aria-pressed='true'] {
  font-weight: 500;
  color: var(--tx);
}

.category[aria-pressed='true']::after {
  content: '';
  position: absolute;
  inset: auto var(--s-3) 0;
  height: 2px;
  background: var(--ac);
  border-radius: 2px;
}

.more-tags {
  flex: none;
  height: 30px;
  padding: 0 var(--s-3);
  margin-left: auto;
  font-size: var(--t-xs);
  color: var(--tx2);
  white-space: nowrap;
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.more-tags:hover {
  color: var(--tx);
  border-color: var(--tx3);
}

.page {
  min-height: 55vh;
  padding-block: var(--s-5) var(--s-7);
}

.bar {
  display: flex;
  gap: var(--s-3);
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--s-4);
}

.bar h2 {
  min-width: 0;
  font: 600 var(--t-md) var(--f-head);
}

.count {
  margin-left: var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.bar-controls {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  align-items: center;
  justify-content: flex-end;
}

.create {
  flex: none;
  height: 36px;
  padding: 0 var(--s-3);
  white-space: nowrap;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(270px, 1fr));
  gap: var(--s-4);
  margin: 0;
  padding: 0;
  list-style: none;
}

.skeleton {
  height: 300px;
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

.notice {
  position: fixed;
  bottom: var(--s-5);
  left: 50%;
  padding: var(--s-2) var(--s-4);
  font-size: var(--t-sm);
  color: var(--bg);
  background: var(--tx);
  border-radius: 999px;
  translate: -50% 0;
  pointer-events: none;
}

.notice-enter-active,
.notice-leave-active {
  transition: opacity 0.2s var(--ease);
}

.notice-enter-from,
.notice-leave-to {
  opacity: 0;
}

@media (max-width: 720px) {
  .rail {
    padding-inline: var(--s-4);
  }

  .hero-rail {
    padding-inline: 0;
  }

  .grid {
    grid-template-columns: 1fr;
  }

  .bar {
    flex-wrap: wrap;
    align-items: flex-start;
  }

  .bar-controls {
    width: 100%;
    justify-content: space-between;
  }

  .filter {
    width: 100%;
  }

  .bar-controls :deep(.sort) {
    flex: 1;
  }

  .bar-controls :deep(.trigger) {
    width: 100%;
  }
}

@media (prefers-reduced-motion: reduce) {
  .skeleton {
    animation: none;
  }
}
</style>
