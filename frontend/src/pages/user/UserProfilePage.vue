<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { CalendarHeatmap } from 'vue3-calendar-heatmap'
import 'vue3-calendar-heatmap/dist/style.css'
import Avatar from '../../components/common/Avatar.vue'
import ContestCatalog from '../../components/common/ContestCatalog.vue'
import ExpandableText from '../../components/common/ExpandableText.vue'
import PuzzleCatalog from '../../components/common/PuzzleCatalog.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import SidebarShell from '../../components/layouts/user/SidebarShell.vue'
import { describeApiError } from '../../config/apiClient'
import SubscribeBellButton from '../../features/notification/components/SubscribeBellButton.vue'
import { fetchUserBell, setUserBell } from '../../features/notification/notificationApi'
import PostList from '../../features/post/components/PostList.vue'
import { mentionsToPlainText } from '../../features/post/mentions'
import { toPuzzleCard } from '../../features/puzzle/puzzleMapper'
import ReportDialog from '../../features/report/components/ReportDialog.vue'
import EditProfileModal from '../../features/user/components/EditProfileModal.vue'
import ProfileAchievementsCarousel from '../../features/user/components/ProfileAchievementsCarousel.vue'
import ProfileBreakdownChart from '../../features/user/components/ProfileBreakdownChart.vue'
import TagList from '../../components/common/TagList.vue'
import '../../styles/richText.css'
import { isRichHtml, sanitizeRichHtml } from '../../utils/sanitizeRichHtml'
import {
  fetchUserContests,
  fetchUserOverview,
  fetchUserPosts,
  fetchUserProfile,
  fetchUserSolvedPuzzles,
  followUser,
  unfollowUser,
} from '../../features/user/userApi'
import { useAuthStore } from '../../stores/authStore'

const PROFILE_TABS = [
  { id: 'overview', label: 'Overview' },
  { id: 'puzzles', label: 'Solved Puzzles' },
  { id: 'contests', label: 'Contests' },
  { id: 'posts', label: 'Posts' },
]

const HEATMAP_COLORS = [
  'var(--s2)',
  'color-mix(in srgb, var(--ac) 20%, var(--s2))',
  'color-mix(in srgb, var(--ac) 40%, var(--s2))',
  'color-mix(in srgb, var(--ac) 60%, var(--s2))',
  'color-mix(in srgb, var(--ac) 80%, var(--s2))',
  'var(--ac)',
]

const EMPTY_OVERVIEW = {
  stats: {
    solvedPuzzles: 0,
    solvedBreakdown: '0 Easy · 0 Medium · 0 Hard',
    contestsEntered: 0,
    acceptedRuns: 0,
    totalRuns: 0,
    acceptanceRate: '0%',
    streakDays: 0,
    longestStreakDays: 0,
  },
  availableYears: [new Date().getUTCFullYear()],
  heatmap: [],
  recentPuzzles: [],
  languages: [],
  difficulties: [],
  mostSolvedTags: [],
  achievements: [],
}

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const profile = ref(null)
const isLoading = ref(true)
const errorMessage = ref('')
const editOpen = ref(false)

// ?i?u h??ng sang trang chi ti?t b?i post khi b?m Comment ? profile.
function openPostComments(post) {
  if (!post?.id) return
  // Phase 1: PostDTO c? th? ch?a c? communityName, n?n d?ng t?n c?ng ??ng fallback ?? route h?p l?.
  const communityName = post.communityName || post.community?.name || 'community'
  router.push({ name: 'community-post', params: { name: communityName, postId: String(post.id) } })
}
// followConfirmed: trạng thái server xác nhận gần nhất; followDesired: trạng thái hiển thị tức thì.
const followConfirmed = ref({ following: false, followersCount: 0, followingCount: 0 })
const followDesired = ref(false)
const followInFlight = ref(false)
const followError = ref('')
const activeTab = ref('overview')
const selectedYear = ref(new Date().getUTCFullYear())
const overview = ref(EMPTY_OVERVIEW)
const overviewLoading = ref(false)
let requestId = 0
let overviewRequestId = 0

const userId = computed(() => {
  const value = Number(route.params.id)
  return Number.isInteger(value) && value > 0 ? value : null
})

// Đối tượng đang báo cáo: { type, id, label }, null nghĩa là hộp thoại đóng.
const reportTarget = ref(null)

function reportPost(post) {
  reportTarget.value = { type: 'POST', id: post.id, label: post.title || mentionsToPlainText(post.content ?? '') }
}
const reportToast = ref('')
let reportToastTimer = null

function showReportToast(message) {
  reportToast.value = message
  if (reportToastTimer) window.clearTimeout(reportToastTimer)
  reportToastTimer = window.setTimeout(() => {
    reportToast.value = ''
  }, 4000)
}

onBeforeUnmount(() => {
  if (reportToastTimer) window.clearTimeout(reportToastTimer)
})

const isOwnProfile = computed(
  () => Boolean(profile.value) && Number(authStore.profile?.id) === Number(profile.value.id),
)

watch(
  () => profile.value,
  (value) => {
    if (!value || followInFlight.value) return
    followConfirmed.value = {
      following: Boolean(value.following),
      followersCount: Number(value.followersCount ?? 0),
      followingCount: Number(value.followingCount ?? 0),
    }
    followDesired.value = followConfirmed.value.following
  },
  { immediate: true },
)

const displayedFollowersCount = computed(() => {
  const delta = (followDesired.value ? 1 : 0) - (followConfirmed.value.following ? 1 : 0)
  return Math.max(0, followConfirmed.value.followersCount + delta)
})

// Mỗi lúc chỉ có một request bay; xong thì gửi tiếp nếu người dùng đổi ý giữa chừng.
async function flushFollow(targetId) {
  if (followInFlight.value || followDesired.value === followConfirmed.value.following) return

  const sent = followDesired.value
  followInFlight.value = true
  try {
    const status = sent ? await followUser(targetId) : await unfollowUser(targetId)
    if (profile.value?.id !== targetId) return
    followConfirmed.value = {
      following: Boolean(status.following),
      followersCount: Number(status.followersCount ?? followConfirmed.value.followersCount),
      followingCount: Number(status.followingCount ?? followConfirmed.value.followingCount),
    }
    profile.value.following = followConfirmed.value.following
    profile.value.followersCount = followConfirmed.value.followersCount
    profile.value.followingCount = followConfirmed.value.followingCount
  } catch (error) {
    if (profile.value?.id !== targetId) return
    followDesired.value = followConfirmed.value.following
    followError.value = describeApiError(error).message || 'Failed to update follow status.'
  } finally {
    if (profile.value?.id === targetId) {
      followInFlight.value = false
    }
  }

  if (profile.value?.id === targetId && followDesired.value !== followConfirmed.value.following) {
    flushFollow(targetId)
  }
}

function handleToggleFollow() {
  if (!profile.value || isOwnProfile.value) return
  if (authStore.status !== 'authenticated') {
    router.push('/login')
    return
  }

  followDesired.value = !followDesired.value
  followError.value = ''
  flushFollow(profile.value.id)
}

const joinedLabel = computed(() => {
  const value = profile.value?.joinedAt
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return `Joined ${date.toLocaleDateString('en-US', { month: 'long', year: 'numeric', timeZone: 'UTC' })}`
})

const currentTab = computed(
  () => PROFILE_TABS.find((tab) => tab.id === activeTab.value) ?? PROFILE_TABS[0],
)

const availableYears = computed(() =>
  overview.value.availableYears?.length ? overview.value.availableYears : [selectedYear.value],
)
const overviewStats = computed(() => overview.value.stats ?? EMPTY_OVERVIEW.stats)
const heatmapValues = computed(() => overview.value.heatmap ?? [])
const heatmapTotal = computed(() =>
  heatmapValues.value.reduce((sum, entry) => sum + Number(entry.count || 0), 0),
)
const heatmapEndDate = computed(() => `${selectedYear.value}-12-31`)
const recentPuzzleCards = computed(() =>
  (overview.value.recentPuzzles ?? []).map((puzzle) => ({ ...toPuzzleCard(puzzle), solved: true })),
)
const formattedAchievements = computed(() =>
  (overview.value.achievements ?? []).map((item) => ({
    ...item,
    date: item.awardedAt
      ? new Date(item.awardedAt).toLocaleDateString('en-US', {
          month: 'short',
          day: '2-digit',
          year: 'numeric',
          timeZone: 'UTC',
        })
      : '',
  })),
)

const puzzleQuery = ref('')
const puzzleDifficulty = ref('')
const puzzlePage = ref(0)
const puzzleSize = ref(10)
const solvedPuzzles = ref([])
const solvedPuzzlesTotal = ref(0)
const solvedPuzzlesHasMore = ref(false)
const puzzlesLoading = ref(false)
const puzzlesError = ref('')
let puzzleSearchTimer = null
let puzzlesRequestId = 0
let puzzlesLoaded = false

const puzzleRangeStart = computed(() =>
  solvedPuzzles.value.length ? puzzlePage.value * puzzleSize.value + 1 : 0,
)
const puzzleRangeEnd = computed(
  () => puzzlePage.value * puzzleSize.value + solvedPuzzles.value.length,
)

async function loadSolvedPuzzles() {
  const id = userId.value
  if (id === null) return
  const token = ++puzzlesRequestId
  puzzlesLoading.value = true
  puzzlesError.value = ''
  try {
    const data = await fetchUserSolvedPuzzles(id, {
      q: puzzleQuery.value.trim(),
      difficulty: puzzleDifficulty.value,
      page: puzzlePage.value,
      size: puzzleSize.value,
    })
    if (token !== puzzlesRequestId) return
    solvedPuzzles.value = (data?.puzzles ?? []).map((puzzle) => ({ ...toPuzzleCard(puzzle), solved: true }))
    solvedPuzzlesTotal.value = Number(data?.totalCount ?? 0)
    solvedPuzzlesHasMore.value = Boolean(data?.hasMore)
    puzzlesLoaded = true
  } catch (error) {
    if (token !== puzzlesRequestId) return
    puzzlesError.value = describeApiError(error).message
    solvedPuzzles.value = []
    solvedPuzzlesHasMore.value = false
  } finally {
    if (token === puzzlesRequestId) puzzlesLoading.value = false
  }
}

function applyPuzzleSearch() {
  clearTimeout(puzzleSearchTimer)
  puzzlePage.value = 0
  if (activeTab.value === 'puzzles') loadSolvedPuzzles()
}

watch(puzzleQuery, () => {
  clearTimeout(puzzleSearchTimer)
  puzzleSearchTimer = setTimeout(applyPuzzleSearch, 300)
})

watch(puzzleDifficulty, () => {
  clearTimeout(puzzleSearchTimer)
  puzzlePage.value = 0
  if (activeTab.value === 'puzzles') loadSolvedPuzzles()
})

function onPuzzleSizeChange() {
  clearTimeout(puzzleSearchTimer)
  puzzlePage.value = 0
  loadSolvedPuzzles()
}

function goToPuzzlePage(target) {
  if (target < 0 || (target > puzzlePage.value && !solvedPuzzlesHasMore.value)) return
  clearTimeout(puzzleSearchTimer)
  puzzlePage.value = target
  loadSolvedPuzzles()
}

const userContests = ref([])
const contestsLoading = ref(false)
const contestsError = ref('')
let contestsLoaded = false
let contestsRequestId = 0

async function loadUserContests() {
  const id = userId.value
  if (id === null) return
  const token = ++contestsRequestId
  contestsLoading.value = true
  contestsError.value = ''
  try {
    const data = await fetchUserContests(id, { page: 0, size: 50 })
    if (token !== contestsRequestId) return
    userContests.value = Array.isArray(data?.contests) ? data.contests : []
    contestsLoaded = true
  } catch (error) {
    if (token !== contestsRequestId) return
    contestsError.value = describeApiError(error).message
    userContests.value = []
  } finally {
    if (token === contestsRequestId) contestsLoading.value = false
  }
}

const userPosts = ref([])
const postsLoading = ref(false)
const postsError = ref('')
const loadingMorePosts = ref(false)
const postsNextCursor = ref(null)
const postsEnd = ref(null)
let postsLoaded = false
let postsRequestId = 0
let postsObserver = null

async function loadUserPosts() {
  const id = userId.value
  if (id === null) return
  const token = ++postsRequestId
  postsLoading.value = true
  postsError.value = ''
  userPosts.value = []
  postsNextCursor.value = null
  try {
    const page = await fetchUserPosts(id, null)
    if (token !== postsRequestId) return
    userPosts.value = Array.isArray(page?.posts) ? page.posts : []
    postsNextCursor.value = page?.nextCursor ?? null
    postsLoaded = true
  } catch (error) {
    if (token !== postsRequestId) return
    postsError.value = describeApiError(error).message
  } finally {
    if (token === postsRequestId) {
      postsLoading.value = false
      observePostsEnd()
    }
  }
}

async function loadMorePosts() {
  const id = userId.value
  if (id === null || postsNextCursor.value === null || loadingMorePosts.value || postsLoading.value) return
  const token = postsRequestId
  loadingMorePosts.value = true
  try {
    const page = await fetchUserPosts(id, postsNextCursor.value)
    if (token !== postsRequestId) return
    userPosts.value = [...userPosts.value, ...(Array.isArray(page?.posts) ? page.posts : [])]
    postsNextCursor.value = page?.nextCursor ?? null
  } catch {
    // Giữ nguyên bài đã tải nếu trang kế tiếp lỗi tạm thời.
  } finally {
    if (token === postsRequestId) {
      loadingMorePosts.value = false
      observePostsEnd()
    }
  }
}

function observePostsEnd() {
  postsObserver?.disconnect()
  if (postsEnd.value && activeTab.value === 'posts' && postsNextCursor.value !== null) {
    postsObserver?.observe(postsEnd.value)
  }
}

watch([postsEnd, activeTab], ([_, tab]) => {
  if (tab === 'puzzles' && !puzzlesLoaded) loadSolvedPuzzles()
  if (tab === 'contests' && !contestsLoaded) loadUserContests()
  if (tab === 'posts' && !postsLoaded) loadUserPosts()
  observePostsEnd()
})

onMounted(() => {
  postsObserver = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) loadMorePosts()
    },
    { rootMargin: '300px' },
  )
  observePostsEnd()
})

onBeforeUnmount(() => {
  clearTimeout(puzzleSearchTimer)
  postsObserver?.disconnect()
})

async function loadOverview(year) {
  const id = userId.value
  if (id === null) return
  const token = ++overviewRequestId
  overviewLoading.value = true
  try {
    const data = await fetchUserOverview(id, year)
    if (token !== overviewRequestId) return
    overview.value = data ?? EMPTY_OVERVIEW
  } catch {
    if (token === overviewRequestId) overview.value = EMPTY_OVERVIEW
  } finally {
    if (token === overviewRequestId) overviewLoading.value = false
  }
}

watch(selectedYear, (year, previousYear) => {
  if (year !== previousYear && profile.value) {
    loadOverview(year)
  }
})

async function loadProfile() {
  const currentRequest = ++requestId
  const id = userId.value
  errorMessage.value = ''
  followError.value = ''
  followInFlight.value = false
  followConfirmed.value = { following: false, followersCount: 0, followingCount: 0 }
  followDesired.value = false
  activeTab.value = 'overview'
  overview.value = EMPTY_OVERVIEW
  solvedPuzzles.value = []
  puzzlesLoaded = false
  userContests.value = []
  contestsLoaded = false
  userPosts.value = []
  postsNextCursor.value = null
  postsLoaded = false

  if (id === null) {
    profile.value = null
    isLoading.value = false
    errorMessage.value = 'This user does not exist.'
    return
  }

  isLoading.value = true
  try {
    const loadedProfile = await fetchUserProfile(id)
    if (currentRequest === requestId) {
      profile.value = loadedProfile
      loadOverview(selectedYear.value)
    }
  } catch (error) {
    if (currentRequest === requestId) {
      profile.value = null
      errorMessage.value = describeApiError(error).message
    }
  } finally {
    if (currentRequest === requestId) isLoading.value = false
  }
}

function handleProfileSaved(savedProfile) {
  profile.value = savedProfile
  if (authStore.profile && Number(authStore.profile.id) === Number(savedProfile.id)) {
    authStore.profile = {
      ...authStore.profile,
      name: savedProfile.name,
      imageUrl: savedProfile.imageUrl,
    }
  }
  editOpen.value = false
}

watch(() => route.params.id, loadProfile, { immediate: true })
</script>

<template>
  <UserNavbar />
  <SidebarShell>
  <main class="page">
    <div v-if="isLoading" class="loading-skeleton">
      <SkeletonCard height="200px" label="Loading profile" />
      <SkeletonCard v-for="placeholder in 2" :key="placeholder" height="120px" />
    </div>

    <p v-else-if="errorMessage" class="state state--error" role="alert">{{ errorMessage }}</p>

    <article v-else-if="profile" class="card">
      <div class="banner" :class="{ 'banner--empty': !profile.bannerUrl }">
        <img v-if="profile.bannerUrl" :src="profile.bannerUrl" alt="" />
      </div>

      <div class="body">
        <div class="head">
          <span class="avatar-frame">
            <Avatar
              :src="profile.imageUrl"
              :name="profile.name"
              :size="96"
              type="user"
              :show-name="false"
              :clickable="false"
              :admin="profile.admin === true"
            />
          </span>

          <button v-if="isOwnProfile" type="button" class="btn" @click="router.push('/settings')">
            Edit Profile
          </button>
          <span v-else class="follow-actions">
            <button
              type="button"
              class="btn"
              :class="{ p: !followDesired }"
              :aria-pressed="followDesired"
              @click="handleToggleFollow"
            >
              {{ followDesired ? 'Following' : 'Follow' }}
            </button>
            <SubscribeBellButton
              :load="() => fetchUserBell(profile.id)"
              :save="(subscribed) => setUserBell(profile.id, subscribed)"
              :watch-key="profile.id"
              label="Notify me when this user posts"
            />
            <button type="button" class="btn report-user" @click="reportTarget = { type: 'USER', id: profile.id, label: profile.name }">
              <svg class="menu-flag" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 21V4M5 4h11l-2 4 2 4H5" /></svg>
              Report user
            </button>
          </span>
        </div>

        <p v-if="followError" class="follow-error" role="alert">{{ followError }}</p>
        <h1 class="name">{{ profile.name }}</h1>
        <ExpandableText v-if="profile.bio" :text="profile.bio" :max-height="168" class="bio-expandable">
          <div
            v-if="isRichHtml(profile.bio)"
            class="bio rich-content"
            v-html="sanitizeRichHtml(profile.bio)"
          ></div>
          <p v-else class="bio">{{ profile.bio }}</p>
        </ExpandableText>
        <div v-if="joinedLabel" class="meta-row">
          <span class="meta-item">
            <svg class="ic" viewBox="0 0 24 24" aria-hidden="true">
              <rect x="3" y="4" width="18" height="17" rx="2" />
              <path d="M8 2v4M16 2v4M3 9h18" />
            </svg>
            {{ joinedLabel }}
          </span>
        </div>
        <p class="counts">
          <span><b>{{ profile.followingCount }}</b> Following</span>
          <span><b>{{ displayedFollowersCount }}</b> Followers</span>
        </p>
      </div>

      <nav class="tabs" role="tablist" aria-label="Profile sections">
        <button
          v-for="tab in PROFILE_TABS"
          :key="tab.id"
          type="button"
          role="tab"
          :aria-selected="activeTab === tab.id"
          @click="activeTab = tab.id"
        >
          {{ tab.label }}
        </button>
      </nav>
    </article>

    <section
      v-if="profile"
      class="tab-panel"
      role="tabpanel"
      :aria-label="currentTab.label"
    >
      <template v-if="activeTab === 'overview'">
        <div class="stats-grid">
          <article class="stat-card">
            <span class="stat-label">Solved Puzzles</span>
            <strong class="stat-value">{{ overviewStats.solvedPuzzles }}</strong>
            <span class="stat-sub">{{ overviewStats.solvedBreakdown }}</span>
          </article>
          <article class="stat-card">
            <span class="stat-label">Contests Entered</span>
            <strong class="stat-value">{{ overviewStats.contestsEntered }}</strong>
            <span class="stat-sub">Official &amp; community rounds</span>
          </article>
          <article class="stat-card">
            <span class="stat-label">Acceptance Rate</span>
            <strong class="stat-value stat-value--ok">{{ overviewStats.acceptanceRate }}</strong>
            <span class="stat-sub">{{ overviewStats.acceptedRuns }} accepted / {{ overviewStats.totalRuns }} runs</span>
          </article>
          <article class="stat-card">
            <span class="stat-label">Streak</span>
            <strong class="stat-value">{{ overviewStats.streakDays }} days</strong>
            <span class="stat-sub">Longest: {{ overviewStats.longestStreakDays }} days</span>
          </article>
        </div>

        <div class="overview-grid">
          <div class="overview-left">
            <section class="panel-card heatmap-card">
              <header class="heatmap-head">
                <div>
                  <h2 class="panel-title">{{ heatmapTotal }} submissions in {{ selectedYear }}</h2>
                  <p class="heatmap-sub">Puzzle submission activity</p>
                </div>
                <label class="year-control">
                  <span class="sr-only">Year</span>
                  <select v-model.number="selectedYear" aria-label="Submission year">
                    <option v-for="year in availableYears" :key="year" :value="year">
                      {{ year }}
                    </option>
                  </select>
                </label>
              </header>

              <div class="heatmap-wrap">
                <CalendarHeatmap
                  :values="heatmapValues"
                  :end-date="heatmapEndDate"
                  :range-color="HEATMAP_COLORS"
                  :round="2"
                  tooltip-unit="submissions"
                />
              </div>
            </section>

            <section class="recent-puzzles">
              <header class="section-head">
                <h2 class="panel-title">Recent Puzzles</h2>
              </header>
              <PuzzleCatalog
                :items="recentPuzzleCards"
                :loading="overviewLoading"
                :columns="2"
                :show-toolbar="false"
              />
            </section>
          </div>

          <aside class="overview-right">
            <ProfileBreakdownChart
              :languages="overview.languages"
              :difficulties="overview.difficulties"
            />
            <TagList :tags="overview.mostSolvedTags" empty-text="No solved tags yet." />
            <ProfileAchievementsCarousel :achievements="formattedAchievements" />
          </aside>
        </div>
      </template>

      <PuzzleCatalog
        v-else-if="activeTab === 'puzzles'"
        v-model:query="puzzleQuery"
        v-model:difficulty="puzzleDifficulty"
        :items="solvedPuzzles"
        :loading="puzzlesLoading"
        :error="puzzlesError"
        :columns="2"
        @retry="loadSolvedPuzzles"
        @search="applyPuzzleSearch"
      >
        <template #footer>
          <div class="table-foot">
            <div class="foot-left">
              <span v-if="solvedPuzzles.length">
                Showing <strong>{{ puzzleRangeStart }}–{{ puzzleRangeEnd }}</strong> of {{ solvedPuzzlesTotal }} puzzles
              </span>
              <span v-else>No puzzles</span>
              <span class="dot">•</span>
              <label class="rows-control">
                Rows:
                <select v-model.number="puzzleSize" aria-label="Puzzles per page" @change="onPuzzleSizeChange">
                  <option :value="10">10 / page</option>
                  <option :value="30">30 / page</option>
                  <option :value="50">50 / page</option>
                </select>
              </label>
            </div>

            <nav class="pager" aria-label="Solved puzzles page navigation">
              <button
                class="page-btn"
                type="button"
                aria-label="Previous page"
                :disabled="puzzlePage === 0 || puzzlesLoading"
                @click="goToPuzzlePage(puzzlePage - 1)"
              >
                <svg class="ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m15 6-6 6 6 6" /></svg>
              </button>
              <span class="page-status">Page {{ puzzlePage + 1 }}</span>
              <button
                class="page-btn"
                type="button"
                aria-label="Next page"
                :disabled="!solvedPuzzlesHasMore || puzzlesLoading"
                @click="goToPuzzlePage(puzzlePage + 1)"
              >
                <svg class="ic" viewBox="0 0 24 24" aria-hidden="true"><path d="m9 6 6 6-6 6" /></svg>
              </button>
            </nav>
          </div>
        </template>
      </PuzzleCatalog>

      <ContestCatalog
        v-else-if="activeTab === 'contests'"
        :items="userContests"
        :loading="contestsLoading"
        :error="contestsError"
        :columns="2"
        :paginated="true"
        empty-text="No contests entered yet."
        @retry="loadUserContests"
      />

      <div v-else-if="activeTab === 'posts'" class="posts-tab">
        <PostList
          :posts="userPosts"
          :loading="postsLoading"
          :error="postsError"
          :current-user-id="authStore.profile?.id ?? null"
          can-report
          @report="reportPost"
          @retry="loadUserPosts"
          @comment="openPostComments"
        />
        <div v-if="postsNextCursor !== null && !postsLoading" ref="postsEnd" class="feed-end" aria-hidden="true"></div>
      </div>
    </section>

    <EditProfileModal
      v-if="isOwnProfile"
      v-model:open="editOpen"
      :profile="profile"
      @saved="handleProfileSaved"
    />

    <ReportDialog :target="reportTarget" @close="reportTarget = null" @reported="showReportToast" />
    <Transition name="toast">
      <div v-if="reportToast" class="toast" role="status">{{ reportToast }}</div>
    </Transition>
  </main>
  </SidebarShell>
</template>

<style scoped>
.page {
  max-width: 1080px;
  margin: 0 auto;
  padding: var(--s-5) var(--s-5) var(--s-8);
}

.card {
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
}

.banner {
  height: clamp(140px, 22vw, 200px);
  background: var(--s2);
}

.banner--empty {
  background: linear-gradient(135deg, var(--ac-soft), transparent 60%), var(--s2);
}

.banner img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.body {
  padding: 0 var(--s-5) var(--s-5);
}

.head {
  display: flex;
  gap: var(--s-4);
  align-items: flex-end;
  justify-content: space-between;
  margin-top: -52px;
  margin-bottom: var(--s-3);
}

.avatar-frame {
  display: inline-flex;
  padding: 4px;
  background: var(--s1);
  border-radius: 50%;
  box-shadow: 0 0 0 1px var(--line2);
}

.name {
  font: 500 24px / 1.2 var(--f-head);
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}

.bio-expandable {
  margin-top: var(--s-2);
}

.bio {
  color: var(--tx);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.meta-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--s-4);
  margin-top: var(--s-3);
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.meta-item b {
  font-weight: 500;
  color: var(--tx);
}

.ic {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.75;
  stroke-linecap: round;
  stroke-linejoin: round;
  flex: none;
}

.counts {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-4);
  margin-top: var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.counts b {
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx);
}

.follow-error {
  margin: var(--s-2) 0 0;
  color: var(--err);
  font-size: var(--t-xs);
}

.tabs {
  display: flex;
  gap: var(--s-1);
  padding: 0 var(--s-5);
  border-top: 1px solid var(--line);
  overflow-x: auto;
}

.tabs button {
  height: 44px;
  padding: 0 var(--s-4);
  font-size: var(--t-sm);
  color: var(--tx2);
  border-bottom: 2px solid transparent;
  white-space: nowrap;
  transition: color 0.15s var(--ease), border-color 0.15s var(--ease);
}

.tabs button:hover {
  color: var(--tx);
}

.tabs button[aria-selected='true'] {
  color: var(--tx);
  border-bottom-color: var(--ac);
}

.tab-panel {
  margin-top: var(--s-5);
}

.panel-card {
  padding: var(--s-5);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.panel-title {
  font: 500 var(--t-md) / 1.3 var(--f-head);
  letter-spacing: -0.01em;
}

.panel-empty {
  margin-top: var(--s-2);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--s-3);
}

.stat-card {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.stat-label {
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.04em;
}

.stat-value {
  font: 500 22px / 1.15 var(--f-head);
  letter-spacing: -0.02em;
  color: var(--tx);
}

.stat-value--ok {
  color: var(--ok);
}

.stat-sub {
  font-size: var(--t-xs);
  color: var(--tx2);
}

.overview-grid {
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(0, 3fr);
  gap: var(--s-5);
  align-items: stretch;
  margin-top: var(--s-5);
}

.overview-left,
.overview-right {
  display: flex;
  flex-direction: column;
  gap: var(--s-5);
  min-width: 0;
}

.heatmap-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding-bottom: var(--s-3);
  margin-bottom: var(--s-4);
  border-bottom: 1px solid var(--line);
}

.heatmap-sub {
  margin-top: 2px;
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.year-control select {
  height: 32px;
  padding: 0 var(--s-3);
  border-radius: var(--r-sm);
  background: var(--s2);
  border: 1px solid var(--line2);
  color: var(--tx);
  font: 400 var(--t-xs) var(--f-head);
  cursor: pointer;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
}

.heatmap-wrap {
  overflow-x: auto;
}

.heatmap-wrap :deep(.vch__container) {
  min-width: 540px;
}

.heatmap-wrap :deep(.vch__container text) {
  fill: var(--tx2);
  font-family: var(--f-head);
  font-size: 9px;
}

.heatmap-wrap :deep(.vch__legend) {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 4px;
  margin-top: var(--s-2);
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.recent-puzzles {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: var(--s-3);
}

.recent-puzzles :deep(.puzzle-catalog) {
  flex: 1;
}

.recent-puzzles :deep(.table-card) {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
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

.feed-end {
  height: 1px;
}

.state {
  padding: var(--s-7) var(--s-5);
  text-align: center;
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.state--error {
  color: var(--bad);
}

@media (max-width: 900px) {
  .stats-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .overview-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 560px) {
  .page {
    padding: var(--s-4) var(--s-3) var(--s-7);
  }

  .stats-grid {
    grid-template-columns: 1fr;
  }

  .banner {
    height: 140px;
  }

  .head {
    margin-top: -44px;
  }

  .body {
    padding: 0 var(--s-4) var(--s-4);
  }

  .tabs {
    padding: 0 var(--s-3);
  }
}
.follow-actions .report-user {
  color: var(--bad);
}

.follow-actions .menu-flag {
  width: 16px;
  height: 16px;
  margin-right: var(--s-2);
  vertical-align: -3px;
}

.follow-actions {
  display: inline-flex;
  align-items: center;
  gap: var(--s-2);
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

.loading-skeleton {
  display: grid;
  gap: var(--s-4);
}
</style>
