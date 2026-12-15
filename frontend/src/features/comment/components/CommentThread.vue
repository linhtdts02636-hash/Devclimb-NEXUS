<script setup>
import { computed, ref, watch } from "vue"
import Avatar from "../../../components/common/Avatar.vue"
import { formatFullDate, formatRelativeTime } from "../../../composables/useRelativeTime"
import CommentComposer from "./CommentComposer.vue"
import { commentToDisplayHtml, commentToPlainText } from "../commentContent"
import CommentReaction from "./CommentReaction.vue"

defineOptions({ name: "CommentThread" })

const props = defineProps({
  comment: { type: Object, required: true },
  // Id user hiện tại để xác định chủ comment (chỉ chủ comment mới được sửa/xóa).
  currentUserId: { type: Number, default: null },
  // True khi người xem được xóa comment của người khác (moderator có REMOVE_CONTENT hoặc admin nền tảng).
  canRemoveOthers: { type: Boolean, default: false },
  // Cờ đánh dấu đây là comment gốc cấp 1. Cấp 2 (reply) render phẳng bên trong component này.
  isRoot: { type: Boolean, default: true },
})

const emit = defineEmits(["reply", "edit", "delete", "react", "report", "load-more-replies"])

// Trạng thái mở/đóng nhánh reply của comment gốc.
const isExpanded = ref(false)

// Khi page báo có reply mới tạo trong nhánh đang đóng, tự mở nhánh để user thấy reply vừa gửi.
watch(
  () => props.comment?.autoExpand,
  (value) => {
    if (value) isExpanded.value = true
  },
)

// Form reply/edit cho comment gốc.
const isReplying = ref(false)
const isEditing = ref(false)
const editDraft = ref("")
// Trạng thái reply/edit theo từng reply cấp 2 (render phẳng, không đệ quy).
const activeReplyId = ref(null)
const activeEditId = ref(null)
const replyEditDraft = ref("")

const replies = computed(() => (Array.isArray(props.comment?.replies) ? props.comment.replies : []))
const directReplyCount = computed(() => Number(props.comment?.directReplyCount || 0))
const hasReplies = computed(() => directReplyCount.value > 0 || replies.value.length > 0)
const hasMoreReplies = computed(() => {
  if (!isExpanded.value) return false
  // Ưu tiên tổng số từ backend để tránh hiện "Show more" sai sau khi delete/resync.
  if (directReplyCount.value > replies.value.length) return true
  // Nếu đã biết tổng và đã tải đủ thì ẩn, kể cả khi cursor cũ còn sót.
  if (directReplyCount.value > 0 && directReplyCount.value <= replies.value.length) return false
  return Boolean(props.comment?.nextRepliesCursor)
})
const isLoadingReplies = computed(() => Boolean(props.comment?.isLoadingReplies))
const replyError = computed(() => props.comment?.repliesError || "")

function isOwnerOf(item) {
  return Number.isInteger(props.currentUserId)
    && props.currentUserId > 0
    && props.currentUserId === item?.author?.userId
}

const isOwner = computed(() => isOwnerOf(props.comment))
// Chỉ người đã đăng nhập mới báo cáo được.
const canReport = computed(() => Number.isInteger(props.currentUserId) && props.currentUserId > 0)
const authorName = computed(() => props.comment?.author?.name?.trim() || "User")

// Nếu comment đã chỉnh sửa thì chỉ hiển thị thời gian từ lúc sửa.
const isEdited = computed(() => Boolean(props.comment?.updatedAt))
const timeLabel = computed(() => {
  if (isEdited.value) return `edited ${formatRelativeTime(props.comment.updatedAt)}`
  return formatRelativeTime(props.comment.createdAt)
})
const timeTitle = computed(() => {
  const source = isEdited.value ? props.comment.updatedAt : props.comment.createdAt
  return formatFullDate(source)
})

function displayName(item) {
  return item?.author?.name?.trim() || "User"
}

function itemTimeLabel(item) {
  if (item?.updatedAt) return `edited ${formatRelativeTime(item.updatedAt)}`
  return formatRelativeTime(item.createdAt)
}

function itemTimeTitle(item) {
  const source = item?.updatedAt || item.createdAt
  return formatFullDate(source)
}

function itemIsEdited(item) {
  return Boolean(item?.updatedAt)
}

// Mở nhánh lần đầu hoặc tải thêm replies của comment gốc.
// Component cha sẽ gọi API và cập nhật lại props.comment.replies.
function showMoreReplies() {
  if (isLoadingReplies.value) return
  if (!isExpanded.value) isExpanded.value = true
  emit("load-more-replies", { commentId: props.comment.id })
}

function hideReplies() {
  isExpanded.value = false
}

// T?o reply cho comment g?c (c?p 2).
// CommentComposer emit submit l? string content n?n nh?n tr?c ti?p string.
function submitReply(content) {
  isReplying.value = false
  return emit("reply", {
    parentId: props.comment.id,
    content,
  })
}

// Tạo reply từ một reply cấp 2: parentId là reply đó để giữ đúng "Replying to @...",
// nhưng UI vẫn hiển thị phẳng ở cấp 2 (do backend + page merge vào comment gốc).
function submitReplyToChild(replyItem, content) {
  activeReplyId.value = null
  return emit("reply", {
    parentId: replyItem.id,
    content,
  })
}

function toggleReply() {
  isReplying.value = !isReplying.value
}

function toggleChildReply(replyId) {
  activeReplyId.value = activeReplyId.value === replyId ? null : replyId
  activeEditId.value = null
}

function startEdit() {
  editDraft.value = props.comment?.content || ""
  isEditing.value = true
}
function cancelEdit() {
  isEditing.value = false
  editDraft.value = props.comment?.content || ""
}

function saveEdit(content) {
  isEditing.value = false
  emit("edit", { commentId: props.comment.id, content })
}

function startChildEdit(replyItem) {
  activeEditId.value = replyItem.id
  replyEditDraft.value = replyItem?.content || ""
  activeReplyId.value = null
}

function cancelChildEdit(replyItem) {
  activeEditId.value = null
  replyEditDraft.value = replyItem?.content || ""
}

function saveChildEdit(replyItem, content) {
  activeEditId.value = null
  emit("edit", { commentId: replyItem.id, content })
}

function handleDelete() {
  emit("delete", props.comment.id)
}

function handleChildDelete(replyItem) {
  emit("delete", replyItem.id)
}
</script>

<template>
  <!-- UI 2 lớp: comment gốc + danh sách reply phẳng (không đệ quy sâu hơn). -->
  <article class="comment-thread" :class="{ 'comment-thread--root': isRoot }">
    <div class="comment-thread__row">
      <Avatar :src="comment.author?.imageUrl || ''" :name="authorName" :user-id="comment.author?.userId ?? null" :size="32" type="user" :show-name="false" />

      <div class="comment-thread__body">
        <div class="comment-thread__meta">
          <span class="comment-thread__author">{{ authorName }}</span>
          <span class="comment-thread__dot">•</span>
          <time class="comment-thread__time" :datetime="isEdited ? comment.updatedAt : comment.createdAt" :title="timeTitle">
            {{ timeLabel }}
          </time>
        </div>

        <CommentComposer
          v-if="isEditing"
          :model-value="editDraft"
          :show-cancel="true"
          submit-label="Save"
          placeholder="Edit your comment..."
          @update:model-value="editDraft = $event"
          @submit="saveEdit"
          @cancel="cancelEdit"
        />
        <div v-else class="comment-thread__content rich-content" v-html="commentToDisplayHtml(comment.content)"></div>

        <div class="comment-thread__actions">
          <!-- Reaction cho comment gốc. -->
          <CommentReaction
            :reaction="comment.reaction"
            @toggle="(reactionType) => emit('react', { commentId: comment.id, reactionType })"
          />
          <button type="button" class="comment-thread__action" @click="toggleReply">Reply</button>
          <template v-if="isOwner">
            <button type="button" class="comment-thread__action" @click="startEdit">Edit</button>
            <button type="button" class="comment-thread__action comment-thread__action--danger" @click="handleDelete">Delete</button>
          </template>
          <!-- Chủ comment không tự báo cáo mình; người khác báo cáo cho quản trị viên nền tảng. -->
          <template v-else>
            <button v-if="canRemoveOthers" type="button" class="comment-thread__action comment-thread__action--danger" @click="handleDelete">Delete</button>
            <button v-if="canReport" type="button" class="comment-thread__action comment-thread__action--danger" @click="emit('report', { commentId: comment.id, content: commentToPlainText(comment.content) })">Report</button>
          </template>
        </div>

        <div v-if="isReplying" class="comment-thread__reply-box">
          <CommentComposer
            :reply-to-name="comment.author?.name || ''"
            :show-cancel="true"
            submit-label="Reply"
            placeholder="Write a reply..."
            @submit="submitReply"
            @cancel="isReplying = false"
          />
        </div>

        <!-- Nút mở nhánh khi đang thu gọn (giữ kiểu cũ: gạch ngang + chữ). -->
        <button
          v-if="hasReplies && !isExpanded"
          type="button"
          class="comment-thread__toggle"
          @click="showMoreReplies"
        >
          <span>{{ isLoadingReplies ? 'Loading...' : 'Show more' }}</span>
        </button>
      </div>
    </div>

    <!-- Nhánh replies cấp 2 (phẳng): có line dọc + elbow nối từng reply giống thread cũ. -->
    <div v-if="isExpanded" class="comment-thread__children">
      <p v-if="replyError" class="comment-thread__error">{{ replyError }}</p>

      <div v-for="reply in replies" :key="reply.id" class="comment-thread__child">
        <div class="comment-thread__row">
          <Avatar :src="reply.author?.imageUrl || ''" :name="displayName(reply)" :user-id="reply.author?.userId ?? null" :size="28" type="user" :show-name="false" />
          <div class="comment-thread__body">
            <div class="comment-thread__meta">
              <span class="comment-thread__author">{{ displayName(reply) }}</span>
              <span class="comment-thread__dot">•</span>
              <time class="comment-thread__time" :datetime="itemIsEdited(reply) ? reply.updatedAt : reply.createdAt" :title="itemTimeTitle(reply)">
                {{ itemTimeLabel(reply) }}
              </time>
            </div>
    <!-- Nhánh replies cấp 2 (phẳng): có line dọc + elbow nối từng reply giống thread cũ. -->
            <p v-if="reply.replyTo?.name" class="comment-thread__replying-to">
              Replying to <span>@{{ reply.replyTo.name }}</span>
            </p>

            <CommentComposer
              v-if="activeEditId === reply.id"
              :model-value="replyEditDraft"
              :show-cancel="true"
              submit-label="Save"
              placeholder="Edit your reply..."
              @update:model-value="replyEditDraft = $event"
              @submit="(payload) => saveChildEdit(reply, payload)"
              @cancel="cancelChildEdit(reply)"
            />
            <!-- Nội dung reply cấp 2; trước đây thiếu nên reply chỉ hiện tên và thời gian. -->
            <div v-else class="comment-thread__content rich-content" v-html="commentToDisplayHtml(reply.content)"></div>

            <div class="comment-thread__actions">
              <CommentReaction
                :reaction="reply.reaction"
                @toggle="(reactionType) => emit('react', { commentId: reply.id, reactionType })"
              />
              <button type="button" class="comment-thread__action" @click="toggleChildReply(reply.id)">Reply</button>
              <template v-if="isOwnerOf(reply)">
                <button type="button" class="comment-thread__action" @click="startChildEdit(reply)">Edit</button>
                <button type="button" class="comment-thread__action comment-thread__action--danger" @click="handleChildDelete(reply)">Delete</button>
              </template>
              <template v-else>
                <button v-if="canRemoveOthers" type="button" class="comment-thread__action comment-thread__action--danger" @click="handleChildDelete(reply)">Delete</button>
                <button v-if="canReport" type="button" class="comment-thread__action comment-thread__action--danger" @click="emit('report', { commentId: reply.id, content: commentToPlainText(reply.content) })">Report</button>
              </template>
            </div>

            <div v-if="activeReplyId === reply.id" class="comment-thread__reply-box">
              <CommentComposer
                :reply-to-name="reply.author?.name || ''"
                :show-cancel="true"
                submit-label="Reply"
                placeholder="Write a reply..."
                @submit="(payload) => submitReplyToChild(reply, payload)"
                @cancel="activeReplyId = null"
              />
            </div>
          </div>
        </div>
      </div>

      <div class="comment-thread__children-footer">
        <button
          v-if="hasMoreReplies"
          type="button"
          class="comment-thread__show-more"
          :disabled="isLoadingReplies"
          @click="showMoreReplies"
        >
          {{ isLoadingReplies ? 'Loading...' : 'Show more' }}
        </button>
        <button type="button" class="comment-thread__hide" @click="hideReplies">Hide</button>
      </div>
    </div>
  </article>
</template>

<style scoped>
.comment-thread {
  min-width: 0;
}

.comment-thread__row {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  gap: 12px;
  align-items: start;
  min-width: 0;
}

.comment-thread__body {
  min-width: 0;
}

.comment-thread__meta {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  margin-bottom: 4px;
  flex-wrap: wrap;
}

.comment-thread__author {
  color: var(--tx);
  font-size: var(--t-sm);
  font-weight: 600;
  min-width: 0;
}

.comment-thread__dot,
.comment-thread__time {
  color: var(--tx3);
  font-size: var(--t-xs);
}

.comment-thread__content {
  margin: 0;
  color: var(--tx);
  font-size: var(--t-sm);
  line-height: 1.65;
  overflow-wrap: anywhere;
  word-break: break-word;
}

.comment-thread__replying-to {
  margin: 0 0 4px;
  color: var(--tx2);
  font-size: var(--t-xs);
}

.comment-thread__replying-to span {
  color: var(--ac);
  font-weight: 500;
}

.comment-thread__actions {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 8px;
  flex-wrap: wrap;
}

.comment-thread__action {
  padding: 0;
  color: var(--tx2);
  font-size: var(--t-xs);
  font-weight: 500;
  background: transparent;
  border: 0;
}

.comment-thread__action:hover {
  color: var(--tx);
}

.comment-thread__action--danger:hover {
  color: var(--bad);
}

.comment-thread__reply-box {
  margin-top: 12px;
  min-width: 0;
}

.comment-thread__toggle,
.comment-thread__show-more,
.comment-thread__hide {
  padding: 0;
  color: var(--ac);
  font-size: var(--t-xs);
  font-weight: 500;
  background: transparent;
  border: 0;
}

.comment-thread__toggle {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}

.comment-thread__toggle-line {
  width: 20px;
  height: 1px;
  background: rgba(106, 137, 167, 0.55);
  flex: 0 0 auto;
}

.comment-thread__hide {
  color: var(--tx2);
}

.comment-thread__hide:hover,
.comment-thread__toggle:hover,
.comment-thread__show-more:hover:not(:disabled) {
  text-decoration: underline;
}

.comment-thread__children {
  /* Ch? 1 c?p nh?nh (c?p 2). V? line d?c + elbow cho t?ng reply ?? gi?ng thread c?. */
  margin-top: 10px;
  margin-left: 20px;
  padding-left: 0;
  min-width: 0;
}

.comment-thread__child {
  position: relative;
  padding-left: 18px;
  min-width: 0;
}

.comment-thread__child + .comment-thread__child {
  margin-top: 12px;
}

/* ???ng d?c c?a nh?nh reply (m?i item t? v? ?? item cu?i c? th? d?ng ??ng v? tr? elbow). */
.comment-thread__child::before {
  content: "";
  position: absolute;
  left: 0;
  top: -10px;
  bottom: -12px;
  width: 1px;
  background: rgba(106, 137, 167, 0.28);
}

.comment-thread__child:first-child::before {
  top: 0;
}

.comment-thread__child:last-child::before {
  bottom: auto;
  height: 16px;
}

/* Elbow ngang n?i t? line d?c sang reply. */
.comment-thread__child::after {
  content: "";
  position: absolute;
  left: 0;
  top: 14px;
  width: 12px;
  height: 10px;
  border-left: 1px solid rgba(106, 137, 167, 0.28);
  border-bottom: 1px solid rgba(106, 137, 167, 0.28);
  border-bottom-left-radius: 8px;
}

.comment-thread__children-footer {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 10px;
  padding-left: 18px;
}

.comment-thread__error {
  margin: 0 0 10px;
  padding-left: 18px;
  color: var(--bad);
  font-size: var(--t-xs);
}

.comment-thread__show-more:disabled {
  opacity: 0.7;
}

@media (max-width: 640px) {
  .comment-thread__row {
    gap: 10px;
  }

  .comment-thread__children {
    /* Mobile vẫn giữ 1 cấp thụt lề nhưng nhỏ hơn để không làm hẹp/vỡ form reply. */
    margin-left: 14px;
  }

  .comment-thread__child {
    padding-left: 14px;
  }

  .comment-thread__child::after {
    width: 10px;
  }

  .comment-thread__children-footer,
  .comment-thread__error {
    padding-left: 14px;
  }
}
</style>
