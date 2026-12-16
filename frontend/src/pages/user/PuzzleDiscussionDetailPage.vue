<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, onBeforeUnmount, ref, watch } from "vue"
import { useRoute } from "vue-router"
import PostCard from "../../components/common/PostCard.vue"
import UserNavbar from "../../components/layouts/user/UserNavbar.vue"
import CommentSection from "../../features/comment/components/CommentSection.vue"
import { useCommentMembers } from "../../features/comment/useCommentMembers"
import {
  createPostComment,
  deleteComment,
  getCommentReplies,
  getPostComments,
  removeCommentReaction,
  setCommentReaction,
  updateComment,
} from "../../features/comment/commentApi"
import {
  applyFlatReplyDeletion,
  findCommentById,
  findRootCommentId,
  normalizeComment,
  normalizeCommentList,
  updateCommentTree,
} from "../../features/comment/commentTree"
import { mentionsToPlainText } from "../../features/post/mentions"
import PostComposerModal from "../../features/post/components/PostComposerModal.vue"
import { fetchCommunity } from "../../features/community/communityApi"
import { getPuzzlePost } from "../../features/post/postApi"
import { fetchPuzzle } from "../../features/puzzle/puzzleApi"
import ReportDialog from "../../features/report/components/ReportDialog.vue"
import { useAuthStore } from "../../stores/authStore"

const route = useRoute()
const authStore = useAuthStore()

const post = ref(null)

// Đối tượng đang báo cáo: { type, id, label }, null nghĩa là hộp thoại đóng.
const reportTarget = ref(null)
const toast = ref("")
let toastTimer = null

function reportPost() {
  reportTarget.value = { type: "POST", id: post.value.id, label: post.value.title || mentionsToPlainText(post.value.content ?? "") }
}

// Báo cáo một comment hoặc reply: comment cũng là một bài post nên dùng loại POST.
function reportComment({ commentId, content }) {
  reportTarget.value = { type: "POST", id: commentId, label: mentionsToPlainText(content ?? ""), noun: "comment" }
}

function showToast(message) {
  toast.value = message
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toast.value = ""
  }, 4000)
}

onBeforeUnmount(() => {
  if (toastTimer) window.clearTimeout(toastTimer)
})

// Sửa bài viết (khác handleEdit bên dưới là sửa comment).
const composerOpen = ref(false)
const editingPost = ref(null)

function handlePostEdit(targetPost) {
  editingPost.value = targetPost
  composerOpen.value = true
}

function handlePostUpdated(updated) {
  if (!post.value) return
  post.value = { ...post.value, ...updated }
}
const comments = ref([])
const commentsNextCursor = ref(null)

const loadingPost = ref(false)
const postError = ref("")
const loadingComments = ref(false)
const loadingMoreComments = ref(false)
const commentsError = ref("")
const submittingComment = ref(false)
const commentDraft = ref("")
const commentSectionRef = ref(null)

const currentUserId = computed(() => authStore.profile?.id ?? null)
// Moderator có REMOVE_CONTENT trong cộng đồng của puzzle hoặc admin nền tảng được xóa comment của người khác.
const canRemoveOthers = ref(false)
// Cộng đồng sở hữu puzzle, dùng để gợi ý @mention thành viên trong ô soạn comment.
const puzzleCommunityName = ref("")
const commentMembers = useCommentMembers(puzzleCommunityName)

async function loadModerationRights() {
  canRemoveOthers.value = authStore.profile?.admin === true
  try {
    const puzzle = await fetchPuzzle(puzzleId.value)
    puzzleCommunityName.value = puzzle.communityName ?? ""
    const community = await fetchCommunity(puzzle.communityName)
    if (community?.membership?.permissions?.includes("REMOVE_CONTENT")) canRemoveOthers.value = true
  } catch {
    // Không lấy được quyền thì chỉ giữ quyền xóa comment của chính mình.
  }
}

const puzzleId = computed(() => Number(route.params.puzzleId))
const postId = computed(() => Number(route.params.postId))

// Chuẩn hóa comment từ API để UI thread có chỗ lưu replies/cursor local.
// Các helper thao tác comment tree được tách ra commentTree.js để dễ test và tái sử dụng.

async function loadPost() {
  loadingPost.value = true
  postError.value = ""
  try {
    post.value = await getPuzzlePost(puzzleId.value, postId.value)
  } catch (error) {
    post.value = null
    postError.value = error?.response?.data?.message || "Could not load this post."
  } finally {
    loadingPost.value = false
  }
}

async function loadComments() {
  loadingComments.value = true
  commentsError.value = ""
  try {
    const page = await getPostComments(postId.value, { limit: 4 })
    comments.value = normalizeCommentList(page?.items)
    commentsNextCursor.value = page?.nextCursor ?? null
  } catch (error) {
    comments.value = []
    commentsNextCursor.value = null
    commentsError.value = error?.response?.data?.message || "Could not load comments."
  } finally {
    loadingComments.value = false
  }
}

async function loadMoreComments() {
  if (loadingMoreComments.value || commentsNextCursor.value == null) return
  loadingMoreComments.value = true
  commentsError.value = ""
  try {
    const page = await getPostComments(postId.value, { before: commentsNextCursor.value, limit: 4 })
    comments.value = [...comments.value, ...normalizeCommentList(page?.items)]
    commentsNextCursor.value = page?.nextCursor ?? null
  } catch (error) {
    commentsError.value = error?.response?.data?.message || "Could not load more comments."
  } finally {
    loadingMoreComments.value = false
  }
}

async function reloadPageData() {
  await Promise.all([loadPost(), loadComments()])
}

async function refreshPostCount() {
  try {
    const latestPost = await getPuzzlePost(puzzleId.value, postId.value)
    // Sau delete cascade, số comment có thể giảm nhiều hơn số node local đã tải.
    // Refetch post để lấy commentCount chuẩn từ backend (không tự trừ theo local tree).
    post.value = latestPost
  } catch {
    // Không chặn UI nếu refetch count thất bại; hành động delete chính đã thành công.
  }
}

async function handleCreateComment(content) {
  if (submittingComment.value) return
  submittingComment.value = true
  commentsError.value = ""
  try {
    const created = normalizeComment(await createPostComment(postId.value, { content, parentId: null }))
    comments.value = [created, ...comments.value]
    // Tạo mới 1 comment thì tăng count local ngay cho phản hồi nhanh.
    if (post.value) post.value = { ...post.value, commentCount: Number(post.value.commentCount || 0) + 1 }
    // Clear ô nhập chỉ khi tạo comment thành công.
    commentDraft.value = ""
  } catch (error) {
    commentsError.value = error?.response?.data?.message || "Could not post comment."
  } finally {
    submittingComment.value = false
  }
}


async function handleReply({ parentId, content }) {
  try {
    const created = normalizeComment(await createPostComment(postId.value, { content, parentId }))
    // UI 2 lớp: reply nào (kể cả reply của reply) cũng được gắn vào danh sách replies của comment gốc cấp 1.
    const rootId = findRootCommentId(comments.value, parentId)
    const rootBefore = findCommentById(comments.value, rootId)
    const wasLoaded = Boolean(rootBefore?.repliesLoaded || (Array.isArray(rootBefore?.replies) && rootBefore.replies.length > 0))

    comments.value = updateCommentTree(comments.value, rootId, (root) => {
      const replies = Array.isArray(root.replies) ? root.replies : []
      const exists = replies.some((reply) => reply.id === created.id)
      return {
        ...root,
        replies: exists ? replies : [...replies, created],
        directReplyCount: Number(root.directReplyCount || 0) + (exists ? 0 : 1),
        repliesLoaded: root.repliesLoaded || wasLoaded,
        // Cờ UI: tự mở nhánh khi reply mới được tạo (đặc biệt hữu ích khi nhánh đang đóng).
        autoExpand: true,
      }
    })

    // Nếu nhánh chưa từng tải replies (reply khi nhánh đang đóng), preload trang đầu
    // để đảm bảo các reply cũ không bị bỏ sót khi user bấm "Show more".
    if (!wasLoaded) {
      try {
        const page = await getCommentReplies(rootId, { after: null, limit: 4 })
        const firstReplies = normalizeCommentList(page?.items)
        comments.value = updateCommentTree(comments.value, rootId, (root) => {
          const existing = Array.isArray(root.replies) ? root.replies : []
          const mergedMap = new Map()
          for (const item of [...firstReplies, ...existing]) mergedMap.set(item.id, item)
          const merged = Array.from(mergedMap.values()).sort((a, b) => Number(a.id) - Number(b.id))
          return {
            ...root,
            replies: merged,
            repliesLoaded: true,
            nextRepliesCursor: page?.nextCursor ?? null,
            isLoadingReplies: false,
            repliesError: "",
          }
        })
      } catch {
        // Reply đã tạo thành công; nếu preload thất bại thì vẫn giữ reply vừa tạo trên UI.
      }
    }

    // Tạo reply mới chỉ thêm 1 node nên tăng count local ngay cho phản hồi nhanh.
    if (post.value) post.value = { ...post.value, commentCount: Number(post.value.commentCount || 0) + 1 }
  } catch (error) {
    commentsError.value = error?.response?.data?.message || "Could not post reply."
  }
}

async function handleLoadMoreReplies({ commentId }) {
  // Với UI 2 lớp, chỉ comment gốc cấp 1 mới có danh sách replies phẳng.
  const target = findCommentById(comments.value, commentId)
  if (!target || target.isLoadingReplies) return

  comments.value = updateCommentTree(comments.value, commentId, (comment) => ({
    ...comment,
    isLoadingReplies: true,
    repliesError: "",
  }))

  try {
    const current = findCommentById(comments.value, commentId)
    // Ưu tiên cursor server trả về. Nếu reply mới được chèn vào cuối mảng, id cuối mảng
    // không còn là mốc phân trang nên chỉ dùng làm fallback khi cursor null.
    const fallbackAfterId = current?.replies?.length ? current.replies[current.replies.length - 1].id : null
    const after = current?.nextRepliesCursor ?? (current?.repliesLoaded ? fallbackAfterId : null)
    const page = await getCommentReplies(commentId, { after, limit: 4 })
    const newReplies = normalizeCommentList(page?.items)
    comments.value = updateCommentTree(comments.value, commentId, (comment) => {
      const existing = Array.isArray(comment.replies) ? comment.replies : []
      const seen = new Set(existing.map((item) => item.id))
      const merged = [...existing, ...newReplies.filter((item) => !seen.has(item.id))]
      return {
        ...comment,
        replies: merged,
        repliesLoaded: true,
        nextRepliesCursor: page?.nextCursor ?? null,
        isLoadingReplies: false,
        repliesError: "",
      }
    })
  } catch (error) {
    comments.value = updateCommentTree(comments.value, commentId, (comment) => ({
      ...comment,
      isLoadingReplies: false,
      repliesError: error?.response?.data?.message || "Could not load replies.",
    }))
  }
}

async function handleEdit({ commentId, content }) {
  const updated = await updateComment(commentId, { content })
  comments.value = updateCommentTree(comments.value, commentId, (comment) => ({
    ...comment,
    ...updated,
    replies: comment.replies || [],
    directReplyCount: Number(updated?.directReplyCount ?? comment.directReplyCount ?? 0),
    nextRepliesCursor: comment.nextRepliesCursor ?? null,
    repliesLoaded: comment.repliesLoaded ?? false,
    isLoadingReplies: false,
    repliesError: "",
  }))
}

async function handleDelete(commentId) {
  await deleteComment(commentId)

  // Nếu xóa comment gốc cấp 1: xóa cả nhánh khỏi danh sách local.
  const rootId = findRootCommentId(comments.value, commentId)
  if (rootId === commentId) {
    comments.value = comments.value.filter((item) => item.id !== commentId)
    await refreshPostCount()
    return
  }

  // Xóa reply trong UI 2 lớp (replies phẳng): phải bỏ cả các con/cháu trong danh sách phẳng.
  let removedCount = 0
  comments.value = updateCommentTree(comments.value, rootId, (root) => {
    const result = applyFlatReplyDeletion(root, commentId)
    removedCount = result.removedCount
    return result.root
  })

  // Nếu không tìm thấy trong local tree (trường hợp hiếm), chỉ cần refetch count.
  if (removedCount > 0) {
    // Resync lại replies của comment gốc từ server để đảm bảo nextCursor/directReplyCount/show more chính xác,
    // đặc biệt khi backend cascade xóa các node con chưa được load lên UI.
    try {
      const page = await getCommentReplies(rootId, { after: null, limit: 4 })
      comments.value = updateCommentTree(comments.value, rootId, (root) => ({
        ...root,
        replies: normalizeCommentList(page?.items),
        directReplyCount: Number(page?.totalCount ?? root.directReplyCount ?? 0),
        nextRepliesCursor: page?.nextCursor ?? null,
        repliesLoaded: true,
        isLoadingReplies: false,
        repliesError: "",
      }))
    } catch {
      // Nếu resync replies lỗi, vẫn giữ trạng thái local đã xóa để UI không bị "hồi sinh".
      comments.value = updateCommentTree(comments.value, rootId, (root) => ({
        ...root,
        isLoadingReplies: false,
      }))
    }
  }

  // Refetch post để lấy commentCount chính xác từ backend (không đếm local tree).
  await refreshPostCount()
}

async function handleReact({ commentId, reactionType }) {
  const target = findCommentById(comments.value, commentId)
  const current = target?.reaction?.myReaction ?? null
  const nextSummary = current === reactionType
    ? await removeCommentReaction(commentId)
    : await setCommentReaction(commentId, reactionType)

  comments.value = updateCommentTree(comments.value, commentId, (comment) => ({
    ...comment,
    reaction: nextSummary,
  }))
}

function focusCommentComposer() {
  commentSectionRef.value?.scrollIntoView({ behavior: "smooth", block: "start" })
  // Đợi scroll/render xong rồi focus textarea trong composer.
  requestAnimationFrame(() => {
    const textarea = commentSectionRef.value?.querySelector?.("[contenteditable=true], textarea")
    textarea?.focus?.()
  })
}

watch(
  () => [route.params.puzzleId, route.params.postId],
  () => {
    comments.value = []
    commentsNextCursor.value = null
    post.value = null
    postError.value = ""
    commentsError.value = ""
    commentDraft.value = ""
    // Route đổi bài phải tải lại cả post lẫn comment; trước đây chỉ loadPost nên danh sách comment luôn trống.
    reloadPageData()
    loadModerationRights()
  },
  { immediate: true },
)
</script>

<template>
  <UserNavbar />
  <main class="page">
    <RouterLink class="back" :to="`/puzzle/${puzzleId}`">← Back to puzzle</RouterLink>

    <SkeletonCard v-if="loadingPost" height="260px" label="Loading post" />
    <p v-else-if="postError" class="state state--error">{{ postError }}</p>

    <PostCard
      v-if="post"
      :post="post"
      :images="post.images ?? []"
      :files="post.files ?? []"
      :tags="post.tags ?? []"
      :current-user-id="currentUserId"
      :comment-count="Number(post.commentCount || 0)"
      :show-comment-action="true"
      can-report
      @report="reportPost"
      @edit="handlePostEdit"
      @comment="focusCommentComposer"
    />

    <div ref="commentSectionRef">
      <CommentSection
        :mention-members="commentMembers"
        v-if="post"
        v-model:draft="commentDraft"
        :comments="comments"
        :current-user-id="currentUserId"
        :can-remove-others="canRemoveOthers"
        :next-cursor="commentsNextCursor"
        :loading="loadingComments"
        :loading-more="loadingMoreComments"
        :error="commentsError"
        :submitting="submittingComment"
        @create="handleCreateComment"
        @reply="handleReply"
        @edit="handleEdit"
        @delete="handleDelete"
        @react="handleReact"
        @report="reportComment"
        @load-more="loadMoreComments"
        @load-more-replies="handleLoadMoreReplies"
      />
    </div>
    <ReportDialog :target="reportTarget" @close="reportTarget = null" @reported="showToast" />
    <Transition name="toast">
      <div v-if="toast" class="toast" role="status">{{ toast }}</div>
    </Transition>
  </main>

  <PostComposerModal
    v-model:open="composerOpen"
    :puzzle-id="puzzleId"
    :post="editingPost"
    @updated="handlePostUpdated"
  />
</template>

<style scoped>
.page {
  max-width: 760px;
  margin: 0 auto;
  padding: var(--s-6) var(--s-4);
  display: grid;
  gap: var(--s-4);
}

.back {
  font-size: var(--t-sm);
  color: var(--tx2);
}

.back:hover {
  color: var(--tx);
}

.state {
  margin: 0;
  color: var(--tx2);
  font-size: var(--t-sm);
}

.state--error {
  color: var(--bad);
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
</style>
