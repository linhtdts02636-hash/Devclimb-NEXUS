<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import PostComposerModal from './PostComposerModal.vue'
import PostList from './PostList.vue'
import { describeApiError } from '../../../config/apiClient'
import { deletePost, getPuzzlePosts } from '../postApi'

const props = defineProps({
  puzzleId: {
    type: Number,
    default: null,
  },
  currentUserId: {
    type: Number,
    default: null,
  },
  authReady: {
    type: Promise,
    default: null,
  },
  solved: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['count'])

const router = useRouter()

const posts = ref([])
const loading = ref(false)
const error = ref('')
const locked = ref(false)
const lockedMessage = ref('')
const nextCursor = ref(null)
const loadingMore = ref(false)
const loadMoreError = ref('')
const actionError = ref('')
const scrollContainer = ref(null)
const feedEnd = ref(null)
const composerOpen = ref(false)
const editingPost = ref(null)

let discussionRequest = 0
let feedEndObserver = null

// Bỏ qua phản hồi cũ nếu người dùng chuyển puzzle trước khi tải xong thảo luận.
async function loadDiscussions() {
  posts.value = []
  nextCursor.value = null
  loadMoreError.value = ''
  actionError.value = ''
  locked.value = false
  lockedMessage.value = ''

  if (!props.puzzleId) {
    loading.value = false
    return
  }
  if (props.authReady && !(await props.authReady)) {
    loading.value = false
    return
  }

  const token = ++discussionRequest
  loading.value = true
  error.value = ''
  try {
    const page = await getPuzzlePosts(props.puzzleId)
    if (token !== discussionRequest) return
    posts.value = page.posts
    nextCursor.value = page.nextCursor
  } catch (requestError) {
    if (token !== discussionRequest) return
    const { code, message } = describeApiError(requestError)
    if (code === 'PUZZLE_DISCUSSION_LOCKED') {
      locked.value = true
      lockedMessage.value = message
    } else {
      error.value = message
    }
  } finally {
    if (token === discussionRequest) loading.value = false
  }
}

async function loadMore() {
  if (nextCursor.value === null || loadingMore.value || loading.value || !props.puzzleId) {
    return
  }

  const targetPuzzleId = props.puzzleId
  loadingMore.value = true
  loadMoreError.value = ''
  try {
    const page = await getPuzzlePosts(targetPuzzleId, nextCursor.value)
    if (props.puzzleId !== targetPuzzleId) return
    posts.value = [...posts.value, ...page.posts]
    nextCursor.value = page.nextCursor
  } catch (requestError) {
    loadMoreError.value = describeApiError(requestError).message
  } finally {
    loadingMore.value = false
    observeFeedEnd()
  }
}

// Quan sát lại điểm cuối danh sách để cuộn vô hạn tự động nạp trang kế tiếp.
function observeFeedEnd() {
  feedEndObserver?.disconnect()
  if (feedEnd.value && !loadMoreError.value) {
    feedEndObserver?.observe(feedEnd.value)
  }
}

function openCreateModal() {
  editingPost.value = null
  actionError.value = ''
  composerOpen.value = true
}

function handleEdit(post) {
  if (post?.author?.userId !== props.currentUserId) return
  editingPost.value = post
  actionError.value = ''
  composerOpen.value = true
}

function openDiscussion(post) {
  if (!post?.id || !props.puzzleId) return
  router.push(`/puzzles/${props.puzzleId}/discussions/${post.id}`)
}

function handleCreated(created) {
  posts.value = [created, ...posts.value]
}

function handleUpdated(updated) {
  posts.value = posts.value.map((item) => (item.id === updated.id ? updated : item))
}

async function handleDelete(post) {
  if (!post?.id || post.author?.userId !== props.currentUserId) return
  actionError.value = ''
  try {
    await deletePost(post.id)
    posts.value = posts.value.filter((item) => item.id !== post.id)
  } catch (requestError) {
    actionError.value = describeApiError(requestError).message
  }
}

watch(
  () => posts.value.length,
  (length) => emit('count', length),
  { immediate: true },
)

watch(feedEnd, observeFeedEnd)
watch(() => props.puzzleId, loadDiscussions, { immediate: true })
// Tự động mở khoá và tải thảo luận ngay khi người dùng vừa nộp bài ACCEPTED.
watch(
  () => props.solved,
  (isSolved) => {
    if (isSolved && locked.value) {
      loadDiscussions()
    }
  },
)

onMounted(() => {
  feedEndObserver = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) loadMore()
    },
    { root: scrollContainer.value, rootMargin: '240px' },
  )
  observeFeedEnd()
})

onBeforeUnmount(() => {
  feedEndObserver?.disconnect()
})
</script>

<template>
  <div ref="scrollContainer" class="puzzle-discussion">
    <div v-if="!locked" class="discussion-toolbar">
      <button type="button" class="btn p create-post-btn" :disabled="!puzzleId || loading" @click="openCreateModal">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>Create post
      </button>
    </div>

    <div v-if="locked" class="discussion-locked" role="status">
      <svg viewBox="0 0 24 24" aria-hidden="true">
        <rect x="4" y="11" width="16" height="10" rx="2" />
        <path d="M8 11V7a4 4 0 0 1 8 0v4" />
      </svg>
      <div class="discussion-locked__body">
        <h2 class="discussion-locked__title">Discussion is locked</h2>
        <p class="discussion-locked__text">{{ lockedMessage }}</p>
      </div>
    </div>

    <template v-else>
      <p v-if="actionError" class="discussion-action-error" role="alert">{{ actionError }}</p>

      <PostList
        :posts="posts"
        :loading="loading"
        :error="error"
        :current-user-id="currentUserId"
        @retry="loadDiscussions"
        @edit="handleEdit"
        @delete="handleDelete"
        @comment="openDiscussion"
      />

      <div
        v-if="nextCursor !== null && !loading && !error"
        ref="feedEnd"
        class="feed-end"
        aria-hidden="true"
      ></div>
      <p v-if="loadingMore" class="feed-status" role="status">Loading more posts…</p>
      <div v-if="loadMoreError" class="feed-status" role="alert">
        <span>{{ loadMoreError }}</span>
        <button type="button" class="btn" @click="loadMore">Try again</button>
      </div>
    </template>

    <PostComposerModal
      v-model:open="composerOpen"
      :puzzle-id="puzzleId"
      :post="editingPost"
      @created="handleCreated"
      @updated="handleUpdated"
    />
  </div>
</template>

<style scoped>
.puzzle-discussion {
  height: 100%;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: var(--s-4);
  scrollbar-color: var(--line2) transparent;
  scrollbar-width: thin;
}

.puzzle-discussion::-webkit-scrollbar {
  width: 5px;
  height: 5px;
}

.puzzle-discussion::-webkit-scrollbar-thumb {
  background: var(--line2);
  border-radius: 999px;
}

.discussion-toolbar {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  margin-bottom: var(--s-3);
}

.create-post-btn {
  height: 34px;
  padding: 0 var(--s-4);
  font-size: var(--t-sm);
}

.create-post-btn svg {
  width: 16px;
  height: 16px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.discussion-action-error {
  margin: 0 0 var(--s-3);
  padding: var(--s-2) var(--s-3);
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 10%, var(--s2));
  border: 1px solid color-mix(in srgb, var(--bad) 35%, var(--line2));
  border-radius: var(--r-sm);
  font: 400 var(--t-xs) var(--f-head);
}

.discussion-locked {
  display: flex;
  align-items: flex-start;
  gap: var(--s-3);
  padding: var(--s-4);
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.discussion-locked svg {
  flex: none;
  width: 18px;
  height: 18px;
  margin-top: 2px;
  color: var(--tx2);
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.discussion-locked__body {
  display: grid;
  gap: 4px;
}

.discussion-locked__title {
  margin: 0;
  color: var(--tx);
  font: 600 var(--t-sm) var(--f-head);
}

.discussion-locked__text {
  margin: 0;
  color: var(--tx2);
  font: 400 var(--t-sm) var(--f-head);
}

.feed-end {
  height: 1px;
}

.feed-status {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--s-2);
  margin: var(--s-3) 0 0;
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-head);
}
</style>
