<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Avatar from '../../components/common/Avatar.vue'
import BaseModal from '../../components/common/BaseModal.vue'
import RichTextEditor from '../../components/common/RichTextEditor.vue'
import PostComposerModal from '../../features/post/components/PostComposerModal.vue'
import PostList from '../../features/post/components/PostList.vue'
import PostWarnDialog from '../../features/post/components/PostWarnDialog.vue'
import ReportDialog from '../../features/report/components/ReportDialog.vue'
import MyWarnings from '../../features/community/components/MyWarnings.vue'
import PuzzleCatalog from '../../components/common/PuzzleCatalog.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import { fetchCommunity, fetchCommunityPuzzles, fetchMembers, fetchRoles, joinCommunity, leaveCommunity } from '../../features/community/communityApi'
import { fetchCommunityTagList } from '../../features/community/communityTagApi'
import CommunityContests from '../../features/contest/components/CommunityContests.vue'
import CommunityDefaultBanner from '../../features/community/components/CommunityDefaultBanner.vue'
import CommunityHeaderActions from '../../features/community/components/CommunityHeaderActions.vue'
import CommunitySideCards from '../../features/community/components/CommunitySideCards.vue'
import CommunitySidebar from '../../features/community/components/CommunitySidebar.vue'
import PinnedPosts from '../../features/community/components/PinnedPosts.vue'
import RoleList from '../../features/community/components/RoleList.vue'
import { mentionsToPlainText } from '../../features/post/mentions'
import { createPost, deletePost, getPinnedPosts, getPosts, setPostPinned } from '../../features/post/postApi'
import { toPuzzleCard } from '../../features/puzzle/puzzleMapper'
import { useAuthStore } from '../../stores/authStore'

const route = useRoute()
const hasCopiedName = ref(false)
let copiedNameTimer = null

async function copyCommunityName() {
  try {
    await navigator.clipboard.writeText(community.value.name)
  } catch {
    // Trình duyệt chặn clipboard (ví dụ trang không phải HTTPS) thì bỏ qua, không báo là đã copy.
    return
  }
  hasCopiedName.value = true
  clearTimeout(copiedNameTimer)
  copiedNameTimer = setTimeout(() => { hasCopiedName.value = false }, 1500)
}
const router = useRouter()
const authStore = useAuthStore()
const dateFormat = new Intl.DateTimeFormat('en', { year: 'numeric', month: 'short', day: 'numeric' })

const TABS = [
  { id: 'posts', label: 'Posts' },
  { id: 'puzzles', label: 'Puzzles' },
  { id: 'contests', label: 'Contests' },
]

const community = ref(null)
const members = ref([])
const mentionRoles = ref([])
const communityTags = ref([])
const communityTagsError = ref('')
const loadStatus = ref('loading') // loading | ready | missing | failed
const loadError = ref('')
const activeTab = ref('posts')
const isMembershipBusy = ref(false)
const actionError = ref('')

const posts = ref([])
const pinnedPosts = ref([])
const nextCursor = ref(null)
const postsLoading = ref(false)
const postsError = ref('')
const loadingMore = ref(false)
const loadMoreError = ref('')
const feedEnd = ref(null)
const composerOpen = ref(false)
const editingPost = ref(null)
const draftTitle = ref('')
const draftContent = ref('')
const composerActive = ref(false)
const inlineComposerRef = ref(null)
const creatingPost = ref(false)
const createPostError = ref('')
const deleteOpen = ref(false)
const deleteTarget = ref(null)
const deleting = ref(false)
const deleteError = ref('')
const warnTargetPost = ref(null)
// Đối tượng đang báo cáo: { type, id, label }, null nghĩa là hộp thoại đóng.
const reportTarget = ref(null)
const toast = ref('')
let toastTimer = null

// Chủ cộng đồng, cùng bất kỳ ai có vai trò cấp quyền Pin posts, Remove posts and comments hoặc Manage members.
const moderators = computed(() => members.value.filter((member) => member.isModerator))
const canPinPosts = computed(() => Boolean(community.value?.membership?.permissions?.includes('PIN_POSTS')))
const canRemoveContent = computed(() => Boolean(community.value?.membership?.permissions?.includes('REMOVE_CONTENT')))
const canAttachFiles = computed(() => Boolean(community.value?.membership?.permissions?.includes('ATTACH_FILES')))
const canWarnMembers = computed(() => Boolean(community.value?.membership?.permissions?.includes('WARN_MEMBERS')))
const canBanMembers = computed(() => Boolean(community.value?.membership?.permissions?.includes('BAN_MEMBERS')))
const canManageMembers = computed(() => Boolean(community.value?.membership?.permissions?.includes('MANAGE_MEMBERS')))
const canMentionEveryone = computed(() => Boolean(community.value?.membership?.permissions?.includes('MENTION_EVERYONE')))
const currentUserId = computed(() => authStore.profile?.id ?? null)
const isAuthenticated = computed(() => authStore.status === 'authenticated')
const isMember = computed(() => Boolean(community.value?.membership?.isMember))
const canPost = computed(() => isAuthenticated.value && isMember.value && Number.isInteger(community.value?.id))

const byNewest = (first, second) => second.id - first.id
const puzzles = ref([])
const puzzlesLoading = ref(false)
const puzzlesError = ref('')

// Tải danh sách puzzle của cộng đồng từ backend API
async function loadCommunityPuzzles() {
  if (!route.params.name) return
  puzzlesLoading.value = true
  puzzlesError.value = ''
  try {
    const data = await fetchCommunityPuzzles(route.params.name)
    puzzles.value = data.map(toPuzzleCard)
  } catch (error) {
    puzzles.value = []
    puzzlesError.value = describeApiError(error).message
  } finally {
    puzzlesLoading.value = false
  }
}

async function loadFeed() {
  posts.value = []
  pinnedPosts.value = []
  nextCursor.value = null
  loadMoreError.value = ''
  if (!Number.isInteger(community.value?.id)) {
    postsLoading.value = false
    return
  }

  postsLoading.value = true
  postsError.value = ''
  try {
    // Bài ghim lấy bằng truy vấn riêng để luôn hiện ở đầu, kể cả khi bài đó nằm ngoài các trang đã tải.
    const [pinned, firstPage] = await Promise.all([getPinnedPosts(community.value.id), getPosts(community.value.id)])
    pinnedPosts.value = pinned
    posts.value = firstPage.posts
    nextCursor.value = firstPage.nextCursor
  } catch (error) {
    postsError.value = describeApiError(error).message
  } finally {
    postsLoading.value = false
  }
}

async function loadMore() {
  if (nextCursor.value === null || loadingMore.value || postsLoading.value) return

  const communityId = community.value.id
  loadingMore.value = true
  loadMoreError.value = ''
  try {
    const page = await getPosts(communityId, nextCursor.value)
    // Người dùng có thể đã chuyển sang cộng đồng khác trong lúc chờ.
    if (community.value?.id !== communityId) return
    posts.value = [...posts.value, ...page.posts]
    nextCursor.value = page.nextCursor
  } catch (error) {
    loadMoreError.value = describeApiError(error).message
  } finally {
    loadingMore.value = false
    observeFeedEnd()
  }
}

let feedEndObserver = null

// Quan sát lại để trình duyệt báo lần nữa nếu điểm cuối vẫn đang nằm trong tầm nhìn (trang vừa tải còn quá ngắn).
function observeFeedEnd() {
  feedEndObserver?.disconnect()
  if (feedEnd.value && !loadMoreError.value) feedEndObserver?.observe(feedEnd.value)
}

async function refreshMembers() {
  try {
    members.value = await fetchMembers(route.params.name)
  } catch (error) {
    actionError.value = describeApiError(error).message
  }
}

async function loadCommunity() {
  loadStatus.value = 'loading'
  try {
    // Hai yêu cầu độc lập nên gửi song song, không chờ nhau.
    const [loadedCommunity, loadedMembers] = await Promise.all([fetchCommunity(route.params.name), fetchMembers(route.params.name)])
    community.value = loadedCommunity
    members.value = loadedMembers
    loadStatus.value = 'ready'
    await Promise.all([loadCommunityTags(), loadFeed()])
  } catch (error) {
    loadStatus.value = error.response?.status === 404 ? 'missing' : 'failed'
    loadError.value = describeApiError(error).message
  }
}

// Tag là phần phụ; lỗi tải tag không được làm hỏng cả trang community.
async function loadCommunityTags() {
  communityTagsError.value = ''
  try {
    communityTags.value = await fetchCommunityTagList(route.params.name)
  } catch (error) {
    communityTags.value = []
    communityTagsError.value = describeApiError(error).message
  }
}

function moveTabWithArrowKeys(event) {
  if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return
  event.preventDefault()
  const step = event.key === 'ArrowRight' ? 1 : -1
  const currentIndex = TABS.findIndex((tab) => tab.id === activeTab.value)
  activeTab.value = TABS[(currentIndex + step + TABS.length) % TABS.length].id
  document.getElementById(`tab-${activeTab.value}`)?.focus()
}

async function changeMembership(action) {
  isMembershipBusy.value = true
  actionError.value = ''
  try {
    await action(route.params.name)
    await loadCommunity()
  } catch (error) {
    actionError.value = describeApiError(error).message
  } finally {
    isMembershipBusy.value = false
  }
}

const MAXIMUM_POST_TITLE_LENGTH = 255
const MAXIMUM_POST_CONTENT_LENGTH = 2000

function hasMeaningfulContent(html) {
  if (typeof html !== 'string') return false
  if (/<img\b/i.test(html)) return true
  const text = html.replace(/<[^>]*>/g, '').replace(/&nbsp;/gi, ' ').trim()
  return text.length > 0
}

// Đăng bài viết mới trực tiếp từ trình soạn thảo nội tuyến trên tab Posts.
async function submitInlinePost() {
  if (!canPost.value || creatingPost.value) return
  createPostError.value = ''

  const trimmedTitle = draftTitle.value.trim()
  if (trimmedTitle.length > MAXIMUM_POST_TITLE_LENGTH) {
    createPostError.value = `Post titles can be at most ${MAXIMUM_POST_TITLE_LENGTH} characters long.`
    return
  }
  if (!hasMeaningfulContent(draftContent.value)) {
    createPostError.value = 'Write something before posting.'
    return
  }
  if (draftContent.value.trim().length > MAXIMUM_POST_CONTENT_LENGTH) {
    createPostError.value = `Post content can be at most ${MAXIMUM_POST_CONTENT_LENGTH} characters long.`
    return
  }

  creatingPost.value = true
  try {
    const created = await createPost(community.value.id, {
      title: trimmedTitle || null,
      content: draftContent.value,
      attachments: [],
    })
    draftTitle.value = ''
    draftContent.value = ''
    composerActive.value = false
    handleCreated(created)
  } catch (error) {
    createPostError.value = describeApiError(error).message
  } finally {
    creatingPost.value = false
  }
}

function handleComposerOutsideClick(event) {
  if (!composerActive.value || creatingPost.value) return
  if (inlineComposerRef.value?.contains(event.target)) return
  // Chỉ thu gọn về trạng thái chờ khi cả tiêu đề và nội dung đều đang trống.
  if (!draftTitle.value.trim() && !hasMeaningfulContent(draftContent.value)) {
    composerActive.value = false
    createPostError.value = ''
  }
}

function handleEdit(post) {
  if (post?.author?.userId !== currentUserId.value) return
  editingPost.value = post
  composerOpen.value = true
}

function handleCreated(post) {
  posts.value = [post, ...posts.value]
  showToast('Post created.')
}

function replacePost(list, updatedPost) {
  return list.map((post) => (post.id === updatedPost.id ? updatedPost : post))
}

function handleUpdated(updatedPost) {
  posts.value = replacePost(posts.value, updatedPost)
  pinnedPosts.value = replacePost(pinnedPosts.value, updatedPost)
  showToast('Post updated.')
}

async function togglePin(post) {
  actionError.value = ''
  try {
    const updatedPost = await setPostPinned(post.id, !post.isPinned)
    posts.value = posts.value.filter((existing) => existing.id !== updatedPost.id)
    pinnedPosts.value = pinnedPosts.value.filter((existing) => existing.id !== updatedPost.id)
    if (updatedPost.isPinned) {
      pinnedPosts.value = [...pinnedPosts.value, updatedPost].sort(byNewest)
    } else if (nextCursor.value === null || updatedPost.id > nextCursor.value) {
      // Bài cũ hơn trang đã tải sẽ tự quay lại bảng tin khi cuộn tới; chèn ngay sẽ làm hỏng con trỏ.
      posts.value = [...posts.value, updatedPost].sort(byNewest)
    }
    showToast(updatedPost.isPinned ? 'Post pinned.' : 'Post unpinned.')
  } catch (error) {
    actionError.value = describeApiError(error).message
  }
}

function requestDelete(post) {
  if (post?.author?.userId !== currentUserId.value && !canRemoveContent.value) return
  deleteTarget.value = post
  deleteError.value = ''
  deleteOpen.value = true
}

function resetDeleteConfirm() {
  deleteOpen.value = false
  deleteTarget.value = null
  deleteError.value = ''
}

function closeDeleteConfirm() {
  if (deleting.value) return
  resetDeleteConfirm()
}

function handleDeleteOpenChange(open) {
  if (!open) closeDeleteConfirm()
}

async function confirmDelete() {
  if (!deleteTarget.value || deleting.value) return

  deleting.value = true
  deleteError.value = ''
  try {
    const postId = deleteTarget.value.id
    await deletePost(postId)
    posts.value = posts.value.filter((post) => post.id !== postId)
    pinnedPosts.value = pinnedPosts.value.filter((post) => post.id !== postId)
    resetDeleteConfirm()
    showToast('Post deleted.')
  } catch (error) {
    deleteError.value = describeApiError(error).message
  } finally {
    deleting.value = false
  }
}

// Backend xoá bài ngay khi cảnh cáo; hộp thoại phát 'warned' trước 'close' nên warnTargetPost còn giá trị ở đây.
function handleWarned(message) {
  const warnedPostId = warnTargetPost.value?.id
  if (warnedPostId !== undefined) {
    posts.value = posts.value.filter((post) => post.id !== warnedPostId)
    pinnedPosts.value = pinnedPosts.value.filter((post) => post.id !== warnedPostId)
  }
  showToast(message)
}

function reportPost(post) {
  reportTarget.value = { type: 'POST', id: post.id, label: post.title || mentionsToPlainText(post.content ?? '') }
}

function reportCommunity() {
  reportTarget.value = { type: 'COMMUNITY', id: community.value.id, label: community.value.name }
}

function showToast(message) {
  toast.value = message
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toast.value = ''
  }, 5000)
}

// ?i?u h??ng sang trang chi ti?t b?i post khi b?m n?t Comment.
function openPostComments(post) {
  if (!post?.id || !community.value?.name) return
  router.push({
    name: 'community-post',
    params: { name: community.value.name, postId: String(post.id) },
  })
}

watch(
  () => route.params.name,
  () => {
    activeTab.value = 'posts'
    actionError.value = ''
    composerOpen.value = false
    editingPost.value = null
    draftTitle.value = ''
    draftContent.value = ''
    composerActive.value = false
    createPostError.value = ''
    puzzles.value = []
    puzzlesError.value = ''
    communityTags.value = []
    communityTagsError.value = ''
    resetDeleteConfirm()
    loadCommunity()
  },
  { immediate: true },
)

watch(activeTab, (tab) => {
  if (tab === 'puzzles') {
    loadCommunityPuzzles()
  }
})

watch(
  () => canMentionEveryone.value && community.value?.name,
  async (communityName) => {
    mentionRoles.value = []
    if (!communityName) return
    try {
      mentionRoles.value = await fetchRoles(communityName)
    } catch {
      // Không tải được danh sách vai trò thì vẫn giữ gợi ý thành viên và @everyone.
    }
  },
  { immediate: true },
)

// Điểm cuối chỉ tồn tại khi còn trang sau, nên theo dõi ref để gắn hoặc gỡ observer đúng lúc.
watch(feedEnd, observeFeedEnd)

onMounted(() => {
  authStore.initialize()
  document.addEventListener('click', handleComposerOutsideClick)
  feedEndObserver = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) loadMore()
    },
    { rootMargin: '400px' },
  )
  observeFeedEnd()
})

onBeforeUnmount(() => {
  if (toastTimer) window.clearTimeout(toastTimer)
  document.removeEventListener('click', handleComposerOutsideClick)
  feedEndObserver?.disconnect()
})
</script>

<template>
  <UserNavbar />
  <div class="shell">
    <CommunitySidebar class="left" :current-community="community" />

    <main class="content">
      <div v-if="loadStatus === 'loading'" class="loading-skeleton">
        <SkeletonCard height="176px" plain label="Loading community" />
        <SkeletonCard height="56px" plain />
      </div>

      <div v-else-if="loadStatus !== 'ready'" class="state" role="alert">
        <h1>{{ loadStatus === 'missing' ? 'Community not found' : 'Could not load this community' }}</h1>
        <p>{{ loadStatus === 'missing' ? 'It may not exist, or it may be private.' : loadError }}</p>
        <RouterLink class="btn" to="/explore/communities">Back to communities</RouterLink>
      </div>

      <template v-else>
        <div class="banner">
          <img v-if="community.bannerUrl" :src="community.bannerUrl" alt="" />
          <CommunityDefaultBanner v-else />
        </div>

        <header class="header">
          <Avatar class="community-avatar" :src="community.imageUrl" :name="community.name" :size="96" :show-name="false" :clickable="false" />
          <div class="identity">
            <h1>
              <span class="prefix">c/</span>{{ community.name }}
              <button type="button" class="copy-name" :aria-label="hasCopiedName ? 'Copied' : 'Copy community name'" :title="hasCopiedName ? 'Copied' : 'Copy community name'" @click="copyCommunityName">
                <svg v-if="!hasCopiedName" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="9" y="9" width="13" height="13" rx="2" /><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" /></svg>
                <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M20 6 9 17l-5-5" /></svg>
              </button>
            </h1>
            <p class="meta">
              <span class="badge">{{ community.isPublic ? 'public' : 'private' }}</span>
              <span><b>{{ community.memberCount }}</b> {{ community.memberCount === 1 ? 'member' : 'members' }}</span>
            </p>
          </div>
          <CommunityHeaderActions :community="community" :active-tab="activeTab" :busy="isMembershipBusy" @join="changeMembership(joinCommunity)" @leave="changeMembership(leaveCommunity)" @report="reportCommunity" />
        </header>
        <p v-if="actionError" class="action-error" role="alert">{{ actionError }}</p>

        <div class="layout">
          <section class="feed">
            <MyWarnings v-if="isMember" :community-name="community.name" />
            <div class="tabs" role="tablist" aria-label="Community sections" @keydown="moveTabWithArrowKeys">
              <button v-for="tab in TABS" :id="`tab-${tab.id}`" :key="tab.id" type="button" role="tab" :aria-selected="activeTab === tab.id" :tabindex="activeTab === tab.id ? 0 : -1" @click="activeTab = tab.id">{{ tab.label }}</button>
            </div>

            <div v-if="activeTab === 'posts'" role="tabpanel" aria-labelledby="tab-posts" class="posts">
              <form
                v-if="canPost"
                ref="inlineComposerRef"
                class="inline-composer"
                data-test="inline-post-composer"
                @submit.prevent="submitInlinePost"
              >
                <RichTextEditor
                  v-model="draftContent"
                  v-model:title="draftTitle"
                  v-model:active="composerActive"
                  type="post"
                  show-title
                  collapsible
                  title-placeholder="Post title (optional)"
                  placeholder="Share something with the community..."
                  :mention-members="members"
                  :mention-roles="mentionRoles"
                  :can-mention-everyone="canMentionEveryone"
                  :current-user-id="currentUserId"
                  :disabled="creatingPost"
                >
                  <template #footer>
                    <div class="inline-composer__foot">
                      <p v-if="createPostError" class="inline-composer__error" role="alert">{{ createPostError }}</p>
                      <button
                        type="submit"
                        class="btn p"
                        data-test="inline-post-submit"
                        :tabindex="composerActive ? 0 : -1"
                        :disabled="creatingPost"
                      >
                        <span v-if="creatingPost" class="spinner" aria-hidden="true"></span>
                        {{ creatingPost ? 'Posting…' : 'Post' }}
                      </button>
                    </div>
                  </template>
                </RichTextEditor>
              </form>
              <PinnedPosts :posts="pinnedPosts" :can-pin="canPinPosts" @unpin="togglePin" />
              <PostList
                :posts="posts"
                :loading="postsLoading"
                :error="postsError"
                :current-user-id="currentUserId"
                :can-remove-others="canRemoveContent"
                :can-pin="canPinPosts"
                :can-warn="canWarnMembers"
                can-report
                @retry="loadFeed"
                @edit="handleEdit"
                @delete="requestDelete"
                @pin="togglePin"
                @warn="warnTargetPost = $event"
                @report="reportPost"
                @comment="openPostComments"
              />
              <div v-if="nextCursor !== null && !postsLoading && !postsError" ref="feedEnd" class="feed-end" aria-hidden="true"></div>
              <p v-if="loadingMore" class="feed-status" role="status">Loading more posts…</p>
              <div v-if="loadMoreError" class="feed-status" role="alert">
                {{ loadMoreError }}
                <button type="button" class="btn" @click="loadMore">Try again</button>
              </div>
            </div>

            <div v-else-if="activeTab === 'puzzles'" role="tabpanel" aria-labelledby="tab-puzzles" class="puzzles-tab">
              <PuzzleCatalog
                :items="puzzles"
                :columns="1"
                :loading="puzzlesLoading"
                :error="puzzlesError"
                @retry="loadCommunityPuzzles"
              />
            </div>

            <div v-else-if="activeTab === 'contests'" role="tabpanel" aria-labelledby="tab-contests" class="contests-tab">
              <CommunityContests
                :community-id="community.id"
                :editable-community-name="community.membership?.permissions?.includes('RUN_CONTESTS') ? community.name : ''"
              />
            </div>

          </section>

          <aside class="side" aria-label="About this community">
            <section class="card">
              <h2>About</h2>
              <p>{{ community.shoutout || 'This community has no description yet.' }}</p>
              <p class="created">Created {{ dateFormat.format(new Date(community.createdAt)) }}</p>
            </section>

            <section class="card">
              <h2>Moderators</h2>
              <ul class="mods">
                <li v-for="moderator in moderators" :key="moderator.userId">
                  <Avatar :src="moderator.imageUrl" :name="moderator.name" :user-id="moderator.userId" type="user" :size="28" :round="true" :show-name="false" />
                  {{ moderator.name }}
                  <svg v-if="moderator.isOwner" class="crown" viewBox="0 0 24 24" aria-label="Owner"><path d="M3 18 5 7l5 5 2-7 2 7 5-5 2 11z" /></svg>
                </li>
              </ul>
            </section>

            <RoleList :community-name="community.name" :members="members" :can-manage-members="canManageMembers" :can-warn-members="canWarnMembers" :can-ban-members="canBanMembers" @members-changed="refreshMembers" />
            <CommunitySideCards :tags="communityTags" :error="communityTagsError" />
          </aside>
        </div>
      </template>
    </main>
  </div>

  <PostComposerModal
    v-if="community"
    v-model:open="composerOpen"
    :community-id="community.id"
    :post="editingPost"
    :can-attach-files="canAttachFiles"
    :members="members"
    :community-name="community.name"
    :can-mention-everyone="community.membership?.permissions?.includes('MENTION_EVERYONE') ?? false"
    @created="handleCreated"
    @updated="handleUpdated"
  />

  <BaseModal
    :open="deleteOpen"
    title="Delete post"
    size="sm"
    :close-on-backdrop="!deleting"
    @update:open="handleDeleteOpenChange"
  >
    <p class="confirm-text">Are you sure you want to delete this post? This cannot be undone.</p>
    <p v-if="deleteTarget?.title" class="confirm-title">"{{ deleteTarget.title }}"</p>
    <p v-if="deleteError" class="confirm-error" role="alert">{{ deleteError }}</p>

    <template #footer>
      <button type="button" class="btn" :disabled="deleting" @click="closeDeleteConfirm">Cancel</button>
      <button type="button" class="btn btn--danger" :disabled="deleting" @click="confirmDelete">
        <span v-if="deleting" class="spinner" aria-hidden="true"></span>
        {{ deleting ? 'Deleting…' : 'Delete post' }}
      </button>
    </template>
  </BaseModal>

  <PostWarnDialog
    v-if="community"
    :community-name="community.name"
    :post="warnTargetPost"
    @close="warnTargetPost = null"
    @warned="handleWarned"
  />

  <ReportDialog :target="reportTarget" @close="reportTarget = null" @reported="showToast" />

  <Transition name="toast">
    <div v-if="toast" class="toast" role="status">{{ toast }}</div>
  </Transition>
</template>

<style scoped src="./CommunityPage.css"></style>
