<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PostCard from '../../components/common/PostCard.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import CommunitySidebar from '../../features/community/components/CommunitySidebar.vue'
import ClearGlassBreakdown from '../../features/home/components/ClearGlassBreakdown.vue'
import CommunityCarousel from '../../features/home/components/CommunityCarousel.vue'
import HomeGreeting from '../../features/home/components/HomeGreeting.vue'
import HomeRightRail from '../../features/home/components/HomeRightRail.vue'
import UserCarousel from '../../features/home/components/UserCarousel.vue'
import { fetchHomeSidebar } from '../../features/home/homeApi'
import { usePostSearch } from '../../features/home/usePostSearch'
import { useHomeRecommendation } from '../../features/home/useHomeRecommendation'
import { mentionsToPlainText } from '../../features/post/mentions'
import PostComposerModal from '../../features/post/components/PostComposerModal.vue'
import PuzzleCard from '../../features/puzzle/components/PuzzleCard.vue'
import { toPuzzleCard } from '../../features/puzzle/puzzleMapper'
import ReportDialog from '../../features/report/components/ReportDialog.vue'
import { useAuthStore } from '../../stores/authStore'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const displayName = computed(() => authStore.profile?.name || 'Khoa')

// Bật chế độ kiểm tra điểm xếp hạng khi URL có ?debug=true.
const isDebugMode = computed(() => route.query.debug === 'true')
const seedInput = ref('')

const {
  seed,
  loading,
  loadingMore,
  error,
  hasMore,
  isEmpty,
  getTraceFor,
  feedStream,
  followedUserIds,
  joinedCommunities,
  loadInitial,
  loadMore,
  toggleFollowUser,
  toggleJoinCommunity,
} = useHomeRecommendation({ debug: isDebugMode.value })

// Đồng bộ ô nhập seed với seed hiện tại do backend trả về hoặc người dùng vừa áp dụng.
watch(
  seed,
  (value) => {
    seedInput.value = value || ''
  },
  { immediate: true },
)

function applySeed() {
  if (loading.value) return
  loadInitial(seedInput.value)
}

// Chế độ tìm bài viết: navbar đẩy ?q=chữ&tag=a&tag=b sang đây, khi đó thay feed đề xuất bằng kết quả tìm.
const searchText = computed(() => {
  const value = Array.isArray(route.query.q) ? route.query.q[0] : route.query.q
  return typeof value === 'string' ? value.trim() : ''
})
const searchTags = computed(() => [route.query.tag].flat().filter((tag) => typeof tag === 'string' && tag))
// Một giá trị tag "java||python" là nhóm có java hoặc python; hiện thành "#java or #python".
function describeTagGroup(group) {
  return group
    .split('||')
    .map((tag) => tag.trim())
    .filter(Boolean)
    .map((tag) => `#${tag.replace(/^#/, '')}`)
    .join(' or ')
}
const isSearching = computed(() => Boolean(searchText.value || searchTags.value.length))
const searchKey = computed(() => JSON.stringify([searchText.value, searchTags.value]))

const {
  posts: searchResults,
  loading: searchLoading,
  loadingMore: searchLoadingMore,
  error: searchError,
  nextCursor: searchNextCursor,
  search: runPostSearch,
  loadMore: loadMoreSearchResults,
  replacePost: replaceSearchResult,
} = usePostSearch()

function startSearch() {
  runPostSearch({ text: searchText.value, tags: searchTags.value })
}

function clearSearch() {
  router.push('/home')
}

// Feed đề xuất chỉ tải khi cần: vào thẳng bằng kết quả tìm thì chưa tải, tới lúc bấm Clear mới tải.
let recommendationRequested = false

function showRecommendations() {
  if (recommendationRequested) return
  recommendationRequested = true
  loadInitial()
}

watch(searchKey, () => {
  if (isSearching.value) startSearch()
  else showRecommendations()
})

const composerOpen = ref(false)
const editingPost = ref(null)

function handleEdit(targetPost) {
  editingPost.value = targetPost
  composerOpen.value = true
}

function handleUpdated(updated) {
  replaceSearchResult(updated)
  feedStream.value = feedStream.value.map((block) =>
    block.kind === 'post' && block.item.post?.id === updated.id
      ? { ...block, item: { ...block.item, post: { ...block.item.post, ...updated } } }
      : block,
  )
}

const sidebarLoading = ref(true)
const upcomingContests = ref([])
const trendingPuzzleTags = ref([])
const trendingPostTags = ref([])

async function loadSidebar() {
  sidebarLoading.value = true
  try {
    const data = await fetchHomeSidebar()
    upcomingContests.value = data.upcomingContests ?? []
    trendingPuzzleTags.value = data.trendingPuzzleTags ?? []
    trendingPostTags.value = data.trendingPostTags ?? []
  } catch {
    // Thanh bên phải là nội dung phụ; lỗi mạng ở đây không chặn feed chính.
  } finally {
    sidebarLoading.value = false
  }
}

// Đối tượng đang báo cáo: { type, id, label }, null nghĩa là hộp thoại đóng.
const reportTarget = ref(null)
const toast = ref('')
let toastTimer = null

function reportPost(post) {
  reportTarget.value = { type: 'POST', id: post.id, label: post.title || mentionsToPlainText(post.content ?? '') }
}

function showToast(message) {
  toast.value = message
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toast.value = ''
  }, 4000)
}

// Điều hướng sang trang chi tiết bài post khi bấm nút Comment từ Home feed.
function openPostComments(post) {
  if (!post?.id) return
  const communityName = post.communityName || post.community?.name || 'community'
  router.push({ name: 'community-post', params: { name: communityName, postId: String(post.id) } })
}

const loadMoreSentinel = ref(null)
let sentinelObserver = null

function disconnectSentinelObserver() {
  if (sentinelObserver) {
    sentinelObserver.disconnect()
    sentinelObserver = null
  }
}

const SENTINEL_ROOT_MARGIN = '0px 0px 700% 0px'

// Theo dõi sentinel ở cuối feed để tải batch tiếp theo khi người dùng cuộn còn cách đáy 7 chiều cao khung nhìn.
function observeSentinel(el) {
  disconnectSentinelObserver()
  if (!el || typeof IntersectionObserver === 'undefined') return

  sentinelObserver = new IntersectionObserver(
    (entries) => {
      const entry = entries[0]
      if (entry?.isIntersecting && hasMore.value && !loading.value && !loadingMore.value) {
        loadMore()
      }
    },
    { rootMargin: SENTINEL_ROOT_MARGIN },
  )
  sentinelObserver.observe(el)
}

watch(loadMoreSentinel, (el) => {
  observeSentinel(el)
})

// Nếu sentinel vẫn nằm trong vùng tải trước sau khi batch trước vừa xong, gắn lại observer để kiểm tra tiếp.
watch(loadingMore, async (isLoadingMore) => {
  if (!isLoadingMore && hasMore.value && !loading.value && loadMoreSentinel.value) {
    await nextTick()
    observeSentinel(loadMoreSentinel.value)
  }
})

onMounted(() => {
  if (isSearching.value) startSearch()
  else showRecommendations()
  loadSidebar()
})

onBeforeUnmount(() => {
  disconnectSentinelObserver()
  if (toastTimer) window.clearTimeout(toastTimer)
})
</script>

<template>
  <div class="home-page">
    <UserNavbar />

    <div class="wrap">
      <CommunitySidebar class="left-rail" />

      <main>
        <div class="main-head">
          <HomeGreeting v-if="!isSearching" :display-name="displayName" />
          <header v-else class="search-head">
            <div class="search-summary">
              <h1>Post results</h1>
              <p>
                <span v-if="searchText" class="search-text">“{{ searchText }}”</span>
                <span v-for="tag in searchTags" :key="tag" class="search-tag">{{ describeTagGroup(tag) }}</span>
              </p>
            </div>
            <button class="btn" type="button" @click="clearSearch">Clear</button>
          </header>
          <form v-if="isDebugMode" class="seed-form" @submit.prevent="applySeed">
            <input
              v-model="seedInput"
              class="seed-input"
              type="text"
              autocomplete="off"
              spellcheck="false"
              placeholder="Seed ID (blank = random)"
              aria-label="Seed ID"
              :disabled="loading"
            />
            <button class="btn seed-apply" type="submit" :disabled="loading">Apply</button>
          </form>
        </div>

        <div v-if="isSearching" class="feed-wrap">
          <div v-if="searchLoading" class="feed" aria-busy="true" aria-label="Searching posts">
            <SkeletonCard height="180px" />
            <SkeletonCard height="180px" />
            <SkeletonCard height="180px" />
          </div>

          <div v-else-if="searchError && !searchResults.length" class="error-box" role="alert">
            <p>{{ searchError }}</p>
            <button class="btn p" type="button" @click="startSearch">Retry</button>
          </div>

          <p v-else-if="!searchResults.length" class="empty">No posts match your search.</p>

          <div v-else class="feed" role="feed" aria-label="Post search results">
            <div v-for="item in searchResults" :key="item.post.id" class="feed-item-wrap">
              <PostCard
                :post="item.post"
                :images="item.post.images ?? []"
                :files="item.post.files ?? []"
                :tags="item.tags ?? []"
                :community-name="item.communityName || ''"
                :community-image-url="item.communityImageUrl || ''"
                :current-user-id="authStore.profile?.id ?? null"
                can-report
                :comment-count="Number(item.post.commentCount || 0)"
                @report="reportPost"
                @edit="handleEdit"
                @comment="openPostComments({ ...item.post, communityName: item.communityName || '' })"
              />
            </div>

            <div v-if="searchError" class="error-box" role="alert">
              <p>{{ searchError }}</p>
              <button class="btn p" type="button" @click="loadMoreSearchResults">Retry</button>
            </div>
            <div v-else-if="searchNextCursor != null" class="load-more-wrap">
              <button class="btn" type="button" :disabled="searchLoadingMore" @click="loadMoreSearchResults">
                {{ searchLoadingMore ? 'Loading...' : 'Load more' }}
              </button>
            </div>
          </div>
        </div>

        <div v-else class="feed-wrap">
          <div v-if="loading" class="feed" aria-busy="true" aria-label="Loading recommendations">
            <SkeletonCard height="180px" />
            <SkeletonCard height="180px" />
            <SkeletonCard height="180px" />
          </div>

          <div v-else-if="error && isEmpty" class="error-box" role="alert">
            <p>{{ error }}</p>
            <button class="btn p" type="button" @click="loadInitial">Retry</button>
          </div>

          <div v-else class="feed" role="feed">
            <template v-for="block in feedStream" :key="block.key">
              <div v-if="block.kind === 'puzzle'" class="feed-item-wrap">
                <PuzzleCard v-bind="toPuzzleCard(block.item)" />
                <ClearGlassBreakdown
                  v-if="isDebugMode"
                  item-type="puzzle"
                  :item-id="block.item.id"
                  :trace-entry="getTraceFor('puzzle', block.item.id)"
                />
              </div>
              <div v-else-if="block.kind === 'post'" class="feed-item-wrap">
                <PostCard
                  :post="block.item.post"
                  :images="block.item.post.images ?? []"
                  :files="block.item.post.files ?? []"
                  :tags="block.item.tags ?? []"
                  :community-name="block.item.communityName || ''"
                  :community-image-url="block.item.communityImageUrl || ''"
                  :current-user-id="authStore.profile?.id ?? null"
                  can-report
                  @report="reportPost"
                  @edit="handleEdit"
                  :comment-count="Number(block.item.post.commentCount || block.item.commentCount || 0)"
                  @comment="openPostComments({ ...block.item.post, communityName: block.item.communityName || '' })"
                />
                <ClearGlassBreakdown
                  v-if="isDebugMode"
                  item-type="post"
                  :item-id="block.item.post.id"
                  :trace-entry="getTraceFor('post', block.item.post.id)"
                />
              </div>
              <CommunityCarousel
                v-else-if="block.kind === 'community-carousel'"
                :communities="block.items"
                :joined-communities="joinedCommunities"
                :debug-mode="isDebugMode"
                :get-trace="getTraceFor"
                @toggle-join="toggleJoinCommunity"
              />
              <UserCarousel
                v-else-if="block.kind === 'user-carousel'"
                :users="block.items"
                :followed-user-ids="followedUserIds"
                :debug-mode="isDebugMode"
                :get-trace="getTraceFor"
                @toggle-follow="toggleFollowUser"
              />
            </template>

            <p v-if="isEmpty" class="empty">
              No recommendations available yet. Solve a puzzle or join a community to get started.
            </p>

            <div ref="loadMoreSentinel" class="load-more-sentinel" aria-hidden="true" />

            <div v-if="!isEmpty && hasMore" class="load-more-wrap">
              <button class="btn" type="button" :disabled="loadingMore" @click="loadMore">
                {{ loadingMore ? 'Loading...' : 'Load more' }}
              </button>
            </div>
          </div>
        </div>
      </main>

      <HomeRightRail
        :upcoming-contests="upcomingContests"
        :trending-puzzle-tags="trendingPuzzleTags"
        :trending-post-tags="trendingPostTags"
        :loading="sidebarLoading"
      />
    </div>

    <ReportDialog :target="reportTarget" @close="reportTarget = null" @reported="showToast" />
    <Transition name="toast">
      <div v-if="toast" class="toast" role="status">{{ toast }}</div>
    </Transition>
    <PostComposerModal
      v-model:open="composerOpen"
      :post="editingPost"
      @updated="handleUpdated"
    />
  </div>
</template>

<style scoped>
.wrap {
  max-width: var(--rail);
  margin: 0 auto;
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr) 300px;
  gap: var(--s-6);
  padding: var(--s-5);
  align-items: start;
}

main {
  min-width: 0;
}

.main-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
}

.search-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  width: 100%;
}

.search-summary {
  display: grid;
  min-width: 0;
  gap: var(--s-1);
}

.search-summary h1 {
  font: 500 var(--t-lg) / 1.3 var(--f-head);
  letter-spacing: -0.01em;
}

.search-summary p {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  margin: 0;
  color: var(--tx2);
  font-size: var(--t-sm);
  overflow-wrap: anywhere;
}

.search-tag {
  color: var(--ac);
  font-family: var(--f-head);
}

.seed-form {
  display: flex;
  align-items: center;
  gap: 6px;
}

.seed-input {
  width: 170px;
  height: 30px;
  padding: 0 var(--s-2);
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  outline: none;
}

.seed-input:focus {
  border-color: var(--ac);
}

.seed-apply {
  height: 30px;
  padding: 0 var(--s-3);
  font: 400 var(--t-xs) var(--f-head);
}

.feed {
  display: grid;
  min-width: 0;
  gap: var(--s-6);
}

.feed-item-wrap {
  display: grid;
  gap: 6px;
  min-width: 0;
}

.feed-section {
  display: grid;
  min-width: 0;
  gap: var(--s-3);
}

.feed-section > * {
  min-width: 0;
  max-width: 100%;
}

.section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--s-3);
}

.section-head h2 {
  font: 500 var(--t-lg) / 1.3 var(--f-head);
  letter-spacing: -0.01em;
}

.section-count {
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-head);
  font-variant-numeric: tabular-nums;
}

.people-card {
  padding: var(--s-3) var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.people-list {
  display: grid;
  gap: var(--s-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.people-list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding: var(--s-2) 0;
}

.people-list li + li {
  border-top: 1px solid var(--line);
}

.person-link {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  min-width: 0;
}

.person-info {
  display: grid;
  min-width: 0;
}

.person-info b {
  font: 500 var(--t-sm) var(--f-head);
}

.person-info small {
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-head);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.follow-btn {
  height: 28px;
  padding: 0 var(--s-3);
  border-radius: 999px;
  background: var(--ac);
  color: var(--ac-ink);
  font: 500 var(--t-xs) var(--f-head);
  flex: none;
}

.follow-btn.is-following {
  background: var(--s2);
  color: var(--tx2);
}

.error-box,
.empty {
  text-align: center;
  color: var(--tx2);
  font-size: var(--t-sm);
  padding: var(--s-6) var(--s-4);
  border: 1px dashed var(--line2);
  border-radius: var(--r);
  display: grid;
  gap: var(--s-3);
  justify-items: center;
}

.load-more-wrap {
  display: flex;
  justify-content: center;
  padding-top: var(--s-2);
}

/* Giữ thanh điều hướng trái cố định khớp với chiều cao navbar (68px) + padding trên (24px). */
.left-rail {
  position: sticky;
  top: 92px;
  /* Sidebar dài hơn màn hình thì tự cuộn bên trong thay vì bị cắt. */
  max-height: calc(100vh - 108px);
  overflow-y: auto;
  overscroll-behavior: contain;
}

.toast {
  position: fixed;
  right: var(--s-5);
  bottom: var(--s-5);
  z-index: 60;
  max-width: 360px;
  padding: var(--s-3) var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
  font-size: var(--t-sm);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.25s var(--ease), transform 0.25s var(--ease);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(16px);
}

@media (max-width: 1160px) {
  .wrap {
    grid-template-columns: 220px minmax(0, 1fr);
  }
}

@media (max-width: 820px) {
  /* Danh sách cộng đồng đã nằm trong menu điện thoại của navbar. */
  .left-rail {
    display: none;
  }

  .wrap {
    grid-template-columns: 1fr;
    gap: var(--s-5);
    padding: var(--s-4) var(--s-4) var(--s-7);
  }
}
</style>
