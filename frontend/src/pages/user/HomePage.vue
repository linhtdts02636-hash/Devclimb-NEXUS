<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import PostCard from '../../components/common/PostCard.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import CommunitySidebar from '../../features/community/components/CommunitySidebar.vue'
import ClearGlassBreakdown from '../../features/home/components/ClearGlassBreakdown.vue'
import CommunityCarousel from '../../features/home/components/CommunityCarousel.vue'
import HomeGreeting from '../../features/home/components/HomeGreeting.vue'
import HomeRightRail from '../../features/home/components/HomeRightRail.vue'
import UserCarousel from '../../features/home/components/UserCarousel.vue'
import { fetchHomeSidebar } from '../../features/home/homeApi'
import { useHomeRecommendation } from '../../features/home/useHomeRecommendation'
import PostComposerModal from '../../features/post/components/PostComposerModal.vue'
import PuzzleCard from '../../features/puzzle/components/PuzzleCard.vue'
import { toPuzzleCard } from '../../features/puzzle/puzzleMapper'
import { useAuthStore } from '../../stores/authStore'

const route = useRoute()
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

const composerOpen = ref(false)
const editingPost = ref(null)

function handleEdit(targetPost) {
  editingPost.value = targetPost
  composerOpen.value = true
}

function handleUpdated(updated) {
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
  loadInitial()
  loadSidebar()
})

onBeforeUnmount(() => {
  disconnectSentinelObserver()
})
</script>

<template>
  <div class="home-page">
    <UserNavbar />

    <div class="wrap">
      <CommunitySidebar class="left-rail" />

      <main>
        <div class="main-head">
          <HomeGreeting :display-name="displayName" />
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

        <div class="feed-wrap">
          <div v-if="loading" class="feed" aria-busy="true" aria-label="Loading recommendations">
            <div class="skeleton-block" />
            <div class="skeleton-block" />
            <div class="skeleton-block" />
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
                  @edit="handleEdit"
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

.seed-form {
  display: flex;
  align-items: center;
  gap: 6px;
}

.seed-input {
  width: 170px;
  height: 30px;
  padding: 0 var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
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
  font: 400 var(--t-xs) var(--f-mono);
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
  font: 400 var(--t-xs) var(--f-mono);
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
  font: 400 var(--t-xs) var(--f-mono);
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

.skeleton-block {
  height: 120px;
  border-radius: var(--r);
  background: var(--s2);
  border: 1px solid var(--line);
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
}

@media (max-width: 1160px) {
  .wrap {
    grid-template-columns: 220px minmax(0, 1fr);
  }
}

@media (max-width: 820px) {
  .left-rail {
    position: static;
  }

  .wrap {
    grid-template-columns: 1fr;
    gap: var(--s-5);
    padding: var(--s-4) var(--s-4) var(--s-7);
  }
}
</style>
