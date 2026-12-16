<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Avatar from './Avatar.vue'
import MentionText from '../../features/post/components/MentionText.vue'
import PostFiles from '../../features/post/components/PostFiles.vue'
import PostImages from '../../features/post/components/PostImages.vue'
import Reaction from '../../features/post/components/Reaction.vue'
import { formatFullDate, formatRelativeTime } from '../../composables/useRelativeTime'
import { isRichHtml, sanitizeRichHtml } from '../../utils/sanitizeRichHtml'
import '../../styles/richText.css'

const props = defineProps({
  post: {
    type: Object,
    required: true,
  },
  // Chỉ truyền khi đã đăng nhập; dùng để hiện nút Sửa/Xóa cho đúng tác giả.
  currentUserId: {
    type: Number,
    default: null,
  },
  // True khi người xem có quyền PIN_POSTS: được ghim/bỏ ghim bài của bất kỳ ai.
  canPin: {
    type: Boolean,
    default: false,
  },
  // True khi trang cha có hộp thoại báo cáo: hiện mục Report cho bài của người khác.
  canReport: {
    type: Boolean,
    default: false,
  },
  // True khi người xem có quyền WARN_MEMBERS: được cảnh cáo tác giả của bài (trừ bài của chính mình).
  canWarn: {
    type: Boolean,
    default: false,
  },
  // True khi người xem có quyền REMOVE_CONTENT trong cộng đồng: được xóa bài của người khác nhưng không được sửa.
  canRemoveOthers: {
    type: Boolean,
    default: false,
  },
  // Ảnh của bài viết, lấy từ PostDTO.images.
  images: {
    type: Array,
    default: () => [],
  },
  // File đính kèm không phải ảnh, lấy từ PostDTO.files.
  files: {
    type: Array,
    default: () => [],
  },
  // Danh sách tên tag của bài viết, hiển thị nội tuyến trong nội dung văn bản.
  tags: {
    type: Array,
    default: () => [],
  },
  // Tên và ảnh cộng đồng nơi bài viết được đăng (hiển thị trên feed tổng hợp như trang Home).
  communityName: {
    type: String,
    default: '',
  },
  communityImageUrl: {
    type: String,
    default: '',
  },
  // Số comment hiển thị cạnh nút Comment.
  commentCount: {
    type: Number,
    default: 0,
  },
  // Ẩn nút Comment khi đang ở chính trang chi tiết bài viết.
  showCommentAction: {
    type: Boolean,
    default: true,
  },
})

const emit = defineEmits(['edit', 'delete', 'pin', 'warn', 'report', 'comment'])

const menuOpen = ref(false)
const rootElement = ref(null)
const router = useRouter()

const viewedImageSource = ref('')

function handleRichContentClick(event) {
  if (event.target?.tagName === 'IMG' && event.target.src) {
    viewedImageSource.value = event.target.src
    return
  }
  const link = event.target?.closest?.('a.mention[href^="/user/"]')
  if (!link || !router?.push) return
  event.preventDefault()
  router.push(link.getAttribute('href'))
}

function closeMenuOnOutsideClick(event) {
  if (!rootElement.value?.contains(event.target)) menuOpen.value = false
}

function closeMenuOnEscape(event) {
  if (event.key !== 'Escape') return
  menuOpen.value = false
  viewedImageSource.value = ''
}

onMounted(() => {
  document.addEventListener('click', closeMenuOnOutsideClick)
  document.addEventListener('keydown', closeMenuOnEscape)
})
onBeforeUnmount(() => {
  document.removeEventListener('click', closeMenuOnOutsideClick)
  document.removeEventListener('keydown', closeMenuOnEscape)
})

const authorName = computed(() => props.post.author?.name?.trim() || 'User')
const avatarUrl = computed(() => props.post.author?.imageUrl || '')
const relativeTime = computed(() => formatRelativeTime(props.post.createdAt))
const fullDate = computed(() => formatFullDate(props.post.createdAt))
const editedAt = computed(() => props.post.updatedAt || null)
const editedLabel = computed(() => (editedAt.value ? formatFullDate(editedAt.value) : ''))

const isAuthor = computed(
  () =>
    Number.isInteger(props.currentUserId) &&
    props.currentUserId > 0 &&
    props.currentUserId === props.post.author?.userId,
)
const canDelete = computed(() => isAuthor.value || props.canRemoveOthers)
const canWarnAuthor = computed(() => props.canWarn && !isAuthor.value)
const canReportPost = computed(() => props.canReport && !isAuthor.value)
const hasActions = computed(() => canDelete.value || props.canPin || canWarnAuthor.value || canReportPost.value)
const authorRole = computed(() => props.post.author?.role ?? null)
const isRichContent = computed(() => isRichHtml(props.post.content))
const sanitizedRichContent = computed(() => (isRichContent.value ? sanitizeRichHtml(props.post.content) : ''))
</script>

<template>
  <article class="post">
    <div v-if="communityName" class="post__community">
      <span class="post__community-label">Posted in</span>
      <Avatar type="community" :src="communityImageUrl" :name="communityName" :size="18" />
    </div>

    <header class="post__header">
      <Avatar :src="avatarUrl" :name="authorName" :user-id="post.author?.userId" :size="26" type="user" :show-name="false" />
      <strong class="post__name">{{ authorName }}</strong>
      <span v-if="authorRole" class="post__role" :style="{ '--role-color': authorRole.color }"><i></i>{{ authorRole.name }}</span>
      <time class="post__time" :datetime="post.createdAt" :title="fullDate">· {{ relativeTime }}</time>
      <span v-if="editedAt" class="post__edited" :title="editedLabel">edited</span>

      <div v-if="hasActions" ref="rootElement" class="post__menu-anchor">
        <button
          type="button"
          class="post__menu-button"
          aria-haspopup="menu"
          :aria-expanded="menuOpen"
          aria-label="Post actions"
          @click="menuOpen = !menuOpen"
        >
          <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="5" cy="12" r="1.2" /><circle cx="12" cy="12" r="1.2" /><circle cx="19" cy="12" r="1.2" /></svg>
        </button>
        <div v-show="menuOpen" class="post__menu" role="menu">
          <button v-if="canPin" type="button" role="menuitem" @click="menuOpen = false; $emit('pin', post)">{{ post.isPinned ? 'Unpin' : 'Pin' }}</button>
          <button v-if="isAuthor" type="button" role="menuitem" @click="menuOpen = false; $emit('edit', post)">Edit</button>
          <button v-if="canWarnAuthor" type="button" role="menuitem" @click="menuOpen = false; $emit('warn', post)">Warn author</button>
          <button v-if="canReportPost" type="button" role="menuitem" class="post__menu-danger" @click="menuOpen = false; $emit('report', post)"><svg class="menu-flag" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 21V4M5 4h11l-2 4 2 4H5" /></svg>Report post</button>
          <button v-if="canDelete" type="button" role="menuitem" class="post__menu-danger" @click="menuOpen = false; $emit('delete', post)">Delete</button>
        </div>
      </div>
    </header>

    <h2 v-if="post.title" class="post__title">{{ post.title }}</h2>
    <div v-if="isRichContent" class="post__content">
      <div class="rich-content" v-html="sanitizedRichContent" @click="handleRichContentClick"></div>
    </div>
    <p v-else-if="post.content || tags?.length" class="post__content">
      <MentionText v-if="post.content" :content="post.content" />
      <span v-if="tags?.length" class="post__tags">
        <span v-for="tag in tags" :key="tag" class="post__tag">#{{ tag }}</span>
      </span>
    </p>

    <Teleport to="body">
      <div v-if="viewedImageSource" class="image-viewer" role="dialog" aria-modal="true" aria-label="Image viewer" @click="viewedImageSource = ''">
        <img class="image-viewer__image" :src="viewedImageSource" alt="" />
        <button type="button" class="image-viewer__close" aria-label="Close" @click="viewedImageSource = ''">×</button>
      </div>
    </Teleport>

    <PostImages v-if="images?.length" :images="images" />
    <PostFiles :files="files" />

    <!-- Footer action: Reaction và nút Comment nằm cạnh nhau. -->
    <div class="post__footer-actions">
      <!-- Reaction tự quản lý state hiển thị; PostCard không mutate post.reaction. -->
      <Reaction
        :post-id="post.id"
        :reaction="post.reaction"
      />

      <button
        v-if="showCommentAction"
        class="post__comment-btn"
        type="button"
        :aria-label="`Open post comments, ${commentCount} comments`"
        title="Comments"
        @click="emit('comment', post)"
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z" />
        </svg>
        <span>{{ commentCount }}</span>
      </button>
    </div>
  </article>
</template>

<style scoped>
.post {
  min-width: 0;
  max-width: 100%;
  padding: var(--s-4) var(--s-4) var(--s-3);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  background: var(--s1);
  overflow-wrap: anywhere;
}

.post__community {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: var(--s-2);
  font-size: var(--t-xs);
  color: var(--tx2);
}

.post__community-label {
  color: var(--tx2);
}

.post__header {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--s-2);
  min-width: 0;
  font-size: var(--t-sm);
}

.post__name {
  min-width: 0;
  overflow: hidden;
  color: var(--tx);
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.post__role {
  display: inline-flex;
  gap: 5px;
  align-items: center;
  padding: 1px 8px 1px 6px;
  font: 500 var(--t-xs) var(--f-head);
  color: var(--role-color);
  white-space: nowrap;
  border: 1px solid var(--role-color);
  border-radius: 999px;
}

.post__role i {
  width: 6px;
  height: 6px;
  background: var(--role-color);
  border-radius: 50%;
}

.post__time,
.post__edited {
  color: var(--tx2);
}

.post__edited {
  font-style: italic;
}

.post__menu-anchor {
  position: relative;
  margin-left: auto;
}

.post__menu-button {
  display: grid;
  place-items: center;
  width: 28px;
  height: 28px;
  border-radius: var(--r-sm);
  color: var(--tx2);
}

.post__menu-button:hover {
  background: var(--s2);
  color: var(--tx);
}

.post__menu-button svg {
  width: 16px;
  height: 16px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.post__menu {
  position: absolute;
  top: calc(100% + 6px);
  right: 0;
  z-index: 20;
  min-width: 140px;
  padding: var(--s-1);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
}

.post__menu button {
  display: flex;
  width: 100%;
  height: 36px;
  padding: 0 var(--s-3);
  align-items: center;
  font-size: var(--t-sm);
  text-align: left;
  border-radius: var(--r-sm);
}

.post__menu button:hover {
  background: var(--s2);
}

.post__menu .post__menu-danger {
  gap: var(--s-2);
  color: var(--bad);
}

.post__menu .menu-flag {
  flex: none;
  width: 16px;
  height: 16px;
}

.post__title {
  margin: var(--s-2) 0 var(--s-1);
  font: 500 var(--t-lg) / 1.35 var(--f-head);
  overflow-wrap: anywhere;
}

.post__content {
  color: var(--tx2);
  font-size: var(--t-sm);
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.post__tags {
  display: inline;
  margin-left: 6px;
}

.post__tag {
  margin-right: 6px;
  font: 400 var(--t-xs) var(--f-head);
  color: var(--ac);
}

.post__footer-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--s-2);
  margin-top: var(--s-3);
}

.post__footer-actions :deep(.reaction) {
  margin-top: 0;
}

.post__comment-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-height: 34px;
  padding: 5px 10px;
  color: var(--tx2);
  font-size: var(--t-sm);
  font-weight: 500;
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.post__comment-btn:hover {
  color: var(--tx);
  background: var(--s3);
}

.post__comment-btn svg {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

@media (max-width: 480px) {
  .post {
    padding: var(--s-3);
    border-radius: var(--r-sm);
  }
}

.image-viewer {
  position: fixed;
  inset: 0;
  z-index: 200;
  display: grid;
  place-items: center;
  background: rgb(0 0 0 / 0.88);
}

.image-viewer__image {
  max-width: min(92vw, 1200px);
  max-height: 88vh;
  object-fit: contain;
}

.image-viewer__close {
  position: absolute;
  top: 16px;
  right: 16px;
  width: 44px;
  height: 44px;
  border: 1px solid var(--line2);
  border-radius: 50%;
  background: var(--s1);
  color: var(--tx);
  font-size: 26px;
  line-height: 1;
  cursor: pointer;
}
</style>
