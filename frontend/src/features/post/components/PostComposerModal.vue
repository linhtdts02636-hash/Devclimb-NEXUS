<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { createPost, createPuzzlePost, updatePost, uploadPostAttachment } from '../postApi'
import {
  ALL_ACCEPT,
  IMAGE_ACCEPT,
  MAXIMUM_ATTACHMENTS,
  describeAttachmentProblem,
} from '../attachmentRules'
import { formatFileSize } from '../fileSize'
import { describeApiError } from '../../../config/apiClient'
import { fetchRoles } from '../../community/communityApi'
import { useAuthStore } from '../../../stores/authStore'
import {
  buildAutoMentions,
  displayToTokens,
  findMentionAtCaret,
  findActiveMention,
  formatMentionToken,
  mentionDisplayOf,
  suggestMentions,
  tokensToDisplay,
} from '../mentions'

const props = defineProps({
  open: {
    type: Boolean,
    default: false,
  },
  communityId: {
    type: Number,
    default: null,
  },
  puzzleId: {
    type: Number,
    default: null,
  },
  // Có post nghĩa là đang sửa; không có post nghĩa là tạo mới.
  post: {
    type: Object,
    default: null,
  },
  // True khi người đăng có quyền ATTACH_FILES; không có thì chỉ được đính kèm ảnh.
  canAttachFiles: {
    type: Boolean,
    default: false,
  },
  // Danh sách thành viên để gợi ý @mention; để trống thì không có gợi ý.
  members: {
    type: Array,
    default: () => [],
  },
  communityName: {
    type: String,
    default: '',
  },
  // True khi người đăng có quyền MENTION_EVERYONE: được gõ @everyone và @vai-trò.
  canMentionEveryone: {
    type: Boolean,
    default: false,
  },
})

const emit = defineEmits(['update:open', 'created', 'updated'])

const title = ref('')
const content = ref('')
const error = ref('')
const submitting = ref(false)
const attachments = ref([])
const attachmentProblems = ref([])
const dragging = ref(false)
const fileInputRef = ref(null)
const titleInputRef = ref(null)
const textareaRef = ref(null)
const authStore = useAuthStore()
const roles = ref([])
const activeMention = ref(null)
const highlightedSuggestion = ref(0)
// Ô soạn chỉ hiện "@Tên"; danh sách này giữ dấu đầy đủ tương ứng để đổi lại khi gửi.
const pickedMentions = ref([])

const suggestions = computed(() =>
  activeMention.value && hasCommunityTarget.value
    ? suggestMentions({
        query: activeMention.value.query,
        members: props.members,
        roles: roles.value,
        canMentionEveryone: props.canMentionEveryone,
        currentUserId: authStore.profile?.id ?? null,
      })
    : [],
)

function updateActiveMention() {
  const caret = textareaRef.value?.selectionStart ?? 0
  activeMention.value = findActiveMention(content.value, caret)
  highlightedSuggestion.value = 0
}

function applySuggestion(candidate) {
  const { start } = activeMention.value
  const caret = textareaRef.value.selectionStart
  const token = mentionDisplayOf(candidate) + ' '
  pickedMentions.value.push({ display: mentionDisplayOf(candidate), token: formatMentionToken(candidate) })
  content.value = content.value.slice(0, start) + token + content.value.slice(caret)
  activeMention.value = null
  nextTick(() => {
    textareaRef.value.focus()
    textareaRef.value.setSelectionRange(start + token.length, start + token.length)
  })
}

// Backspace/Delete sát một mention thì xóa cả mention, không để lại nửa tên như "@ab".
function deleteWholeMention(event) {
  const box = textareaRef.value
  if (box.selectionStart !== box.selectionEnd || event.ctrlKey || event.metaKey || event.altKey) return false
  const direction = event.key === 'Backspace' ? 'backward' : 'forward'
  const found = findMentionAtCaret(content.value, box.selectionStart, knownMentions.value, direction)
  if (!found) return false
  event.preventDefault()
  content.value = content.value.slice(0, found.start) + content.value.slice(found.end)
  activeMention.value = null
  nextTick(() => box.setSelectionRange(found.start, found.start))
  return true
}

function handleMentionKeydown(event) {
  if ((event.key === 'Backspace' || event.key === 'Delete') && hasCommunityTarget.value && deleteWholeMention(event)) return
  if (!suggestions.value.length) return
  if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
    event.preventDefault()
    const step = event.key === 'ArrowDown' ? 1 : -1
    highlightedSuggestion.value = (highlightedSuggestion.value + step + suggestions.value.length) % suggestions.value.length
  } else if (event.key === 'Enter' || event.key === 'Tab') {
    event.preventDefault()
    applySuggestion(suggestions.value[highlightedSuggestion.value])
  } else if (event.key === 'Escape') {
    // Chỉ đóng gợi ý, không đóng hộp thoại.
    event.stopPropagation()
    activeMention.value = null
  }
}

watch(
  () => props.canMentionEveryone && props.communityName,
  async (communityName) => {
    roles.value = []
    if (!communityName) return
    try {
      roles.value = await fetchRoles(communityName)
    } catch {
      // Không có danh sách vai trò thì chỉ mất gợi ý vai trò; @everyone và người dùng vẫn dùng được.
    }
  },
  { immediate: true },
)

const isEditing = computed(() => Number.isInteger(props.post?.id))
const hasCommunityTarget = computed(() => Number.isInteger(props.communityId) && props.communityId > 0)
const hasPuzzleTarget = computed(() => Number.isInteger(props.puzzleId) && props.puzzleId > 0)
const trimmedTitle = computed(() => title.value.trim())
const trimmedContent = computed(() => content.value.trim())
// Mention đã chọn đứng cuối nên thắng khi trùng tên với mention tự nhận từ chữ gõ tay.
const knownMentions = computed(() => [
  ...(hasCommunityTarget.value
    ? buildAutoMentions({
        members: props.members,
        roles: roles.value,
        canMentionEveryone: props.canMentionEveryone,
        currentUserId: authStore.profile?.id ?? null,
      })
    : []),
  ...pickedMentions.value,
])
const contentToSend = computed(() => displayToTokens(trimmedContent.value, knownMentions.value))
const canSubmit = computed(() => {
  if (submitting.value || trimmedContent.value.length === 0) {
    return false
  }

  if (isEditing.value) {
    return true
  }

  return hasCommunityTarget.value || hasPuzzleTarget.value
})

function addFiles(fileList) {
  const problems = []
  for (const file of fileList) {
    if (attachments.value.length >= MAXIMUM_ATTACHMENTS) {
      problems.push(`You can attach up to ${MAXIMUM_ATTACHMENTS} files per post.`)
      break
    }
    const problem = describeAttachmentProblem(file, props.canAttachFiles)
    if (problem) {
      problems.push(problem)
      continue
    }
    attachments.value.push(file)
  }
  attachmentProblems.value = problems
}

function handleFileInput(event) {
  addFiles(Array.from(event.target.files ?? []))
  // Xoá giá trị để chọn lại cùng một file vẫn kích hoạt sự kiện change.
  event.target.value = ''
}

function handleDrop(event) {
  dragging.value = false
  if (submitting.value) return
  addFiles(Array.from(event.dataTransfer?.files ?? []))
}

function removeAttachment(index) {
  attachments.value.splice(index, 1)
  attachmentProblems.value = []
}

function resetForm() {
  title.value = ''
  content.value = ''
  pickedMentions.value = []
  error.value = ''
  attachments.value = []
  attachmentProblems.value = []
  dragging.value = false
  submitting.value = false
}

function syncFields() {
  resetForm()
  title.value = props.post?.title || ''
  const display = tokensToDisplay(props.post?.content || '')
  content.value = display.text
  pickedMentions.value = display.mentions
}

watch(
  [() => props.open, () => props.post],
  ([open]) => {
    if (open) {
      syncFields()
      nextTick(() => titleInputRef.value?.focus())
      return
    }

    resetForm()
  },
  { immediate: true },
)

async function submit() {
  if (trimmedContent.value.length === 0) {
    error.value = 'Post content cannot be empty.'
    textareaRef.value?.focus()
    return
  }

  if (submitting.value) {
    return
  }

  if (isEditing.value) {
    submitting.value = true
    error.value = ''

    try {
      const updated = await updatePost(props.post.id, {
        title: trimmedTitle.value,
        content: contentToSend.value,
      })
      emit('updated', updated)
      emit('update:open', false)
    } catch (requestError) {
      error.value = describeApiError(requestError).message
    } finally {
      submitting.value = false
    }
    return
  }

  if (!hasCommunityTarget.value && !hasPuzzleTarget.value) {
    error.value = 'Invalid target.'
    return
  }

  submitting.value = true
  error.value = ''

  try {
    let post
    if (hasPuzzleTarget.value) {
      post = await createPuzzlePost(props.puzzleId, {
        title: trimmedTitle.value,
        content: trimmedContent.value,
      })
    } else {
      const uploaded = await Promise.all(attachments.value.map((file) => uploadPostAttachment(props.communityId, file)))
      post = await createPost(props.communityId, {
        title: trimmedTitle.value,
        content: contentToSend.value,
        attachments: uploaded,
      })
    }
    emit('created', post)
    emit('update:open', false)
  } catch (requestError) {
    error.value = describeApiError(requestError).message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <BaseModal
    :open="open"
    :title="isEditing ? 'Edit post' : 'Create post'"
    size="md"
    :close-on-backdrop="!submitting"
    @update:open="$emit('update:open', $event)"
  >
    <form id="post-composer-form" novalidate @submit.prevent="submit">
      <p class="composer__context">
        <template v-if="isEditing">
          Edit the title and content. Attachments cannot be changed.
        </template>
        <template v-else-if="hasPuzzleTarget">
          Posting in puzzle <span class="mono">#{{ puzzleId }}</span>
        </template>
        <template v-else>
          Posting in community <span class="mono">#{{ communityId }}</span>
        </template>
      </p>

      <div class="composer__field">
        <label class="composer__label" for="post-title">Title</label>
        <input
          id="post-title"
          ref="titleInputRef"
          v-model="title"
          class="composer__input"
          type="text"
          maxlength="255"
          placeholder="Post title (optional)"
          :aria-invalid="Boolean(error)"
          @input="error = ''"
          @keydown.ctrl.enter.prevent="submit"
          @keydown.meta.enter.prevent="submit"
        />
        <span class="composer__hint">Optional · {{ title.length }}/255 characters</span>
      </div>

      <div class="composer__field">
        <label class="composer__label" for="post-content">Content</label>
        <div class="composer__mention">
          <textarea
            id="post-content"
            ref="textareaRef"
            v-model="content"
            class="composer__textarea"
            :placeholder="hasCommunityTarget ? 'What\'s on your mind? Type @ to mention someone.' : 'What\'s on your mind?'"
            :aria-invalid="Boolean(error)"
            role="combobox"
            aria-autocomplete="list"
            :aria-expanded="suggestions.length > 0"
            aria-controls="mention-suggestions"
            @input="error = ''; updateActiveMention()"
            @click="updateActiveMention"
            @keydown="handleMentionKeydown"
            @keydown.ctrl.enter.prevent="submit"
            @keydown.meta.enter.prevent="submit"
          ></textarea>
          <ul v-if="suggestions.length" id="mention-suggestions" class="composer__suggestions" role="listbox">
            <li
              v-for="(candidate, index) in suggestions"
              :key="candidate.kind + candidate.id"
              role="option"
              :aria-selected="index === highlightedSuggestion"
              @mousedown.prevent="applySuggestion(candidate)"
            >
              <span>{{ candidate.name }}</span>
              <small>{{ candidate.kind === 'user' ? 'Member' : candidate.kind === 'role' ? 'Role' : 'Notify all members' }}</small>
            </li>
          </ul>
        </div>
      </div>

      <div v-if="!isEditing && hasCommunityTarget" class="composer__field composer__attach">
        <span class="composer__label">Attachments</span>
        <div
          class="composer__drop"
          :class="{ 'composer__drop--over': dragging }"
          @dragover.prevent="dragging = true"
          @dragleave="dragging = false"
          @drop.prevent="handleDrop"
        >
          <button
            type="button"
            class="btn btn--ghost"
            :disabled="submitting || attachments.length >= MAXIMUM_ATTACHMENTS"
            @click="fileInputRef?.click()"
          >
            {{ canAttachFiles ? 'Add photos or files' : 'Add photos' }}
          </button>
          <span class="composer__hint">
            or drop here · Images up to 5 MB<template v-if="canAttachFiles">, other files up to 20 MB</template>
          </span>
          <input
            ref="fileInputRef"
            class="composer__file-input"
            type="file"
            multiple
            :accept="canAttachFiles ? ALL_ACCEPT : IMAGE_ACCEPT"
            @change="handleFileInput"
          />
        </div>
        <ul v-if="attachments.length" class="composer__chips">
          <li v-for="(file, index) in attachments" :key="`${file.name}-${index}`" class="composer__chip">
            <span class="composer__chip-name">{{ file.name }}</span>
            <small class="mono">{{ formatFileSize(file.size) }}</small>
            <button
              type="button"
              class="composer__chip-remove"
              :disabled="submitting"
              :aria-label="`Remove ${file.name}`"
              @click="removeAttachment(index)"
            >
              ×
            </button>
          </li>
        </ul>
        <ul v-if="attachmentProblems.length" class="composer__problems" role="alert">
          <li v-for="problem in attachmentProblems" :key="problem">{{ problem }}</li>
        </ul>
      </div>

      <div class="composer__meta">
        <span class="mono">{{ content.length }} characters</span>
        <span class="composer__shortcut">Ctrl/⌘ + Enter to submit</span>
      </div>

      <p v-if="error" class="composer__error" role="alert">
        {{ error }}
      </p>
    </form>

    <template #footer>
      <button
        type="button"
        class="btn btn--ghost"
        :disabled="submitting"
        @click="$emit('update:open', false)"
      >
        Cancel
      </button>
      <button
        type="submit"
        form="post-composer-form"
        class="btn btn--primary"
        :disabled="!canSubmit"
      >
        <span v-if="submitting" class="spinner" aria-hidden="true"></span>
        <template v-if="isEditing">
          {{ submitting ? 'Saving…' : 'Save changes' }}
        </template>
        <template v-else>
          {{ submitting ? 'Posting…' : 'Post' }}
        </template>
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.composer__context {
  margin-bottom: 10px;
  color: var(--tx2);
  font-size: 14px;
}

.composer__field {
  display: grid;
  gap: 6px;
}

.composer__field + .composer__field {
  margin-top: 14px;
}

.composer__label {
  color: var(--tx);
  font-size: 13px;
  font-weight: 600;
}

.composer__input,
.composer__textarea {
  display: block;
  width: 100%;
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  background: var(--bg);
  color: var(--tx);
  font-size: 15px;
  line-height: 1.6;
}

.composer__input {
  padding: 10px 12px;
}

.composer__textarea {
  min-height: 168px;
  padding: 12px 14px;
  resize: vertical;
}

.composer__input::placeholder,
.composer__textarea::placeholder {
  color: var(--tx2);
}

.composer__input:focus,
.composer__textarea:focus {
  border-color: var(--ac);
  outline: none;
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.composer__input[aria-invalid='true'],
.composer__textarea[aria-invalid='true'] {
  border-color: var(--bad);
}

.composer__hint {
  color: var(--tx2);
  font-size: 12px;
  text-align: right;
}

.composer__meta {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 8px;
  color: var(--tx2);
  font-size: 12px;
}

.composer__shortcut {
  font-family: var(--mono);
}

.composer__error {
  margin-top: 12px;
  padding: 10px 12px;
  border: 1px solid color-mix(in srgb, var(--bad) 36%, transparent);
  border-radius: var(--r-sm);
  background: color-mix(in srgb, var(--bad) 8%, transparent);
  color: var(--bad);
  font-size: 13px;
  line-height: 1.45;
}

.composer__attach {
  margin-top: 14px;
}

.composer__drop {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border: 1px dashed var(--line2);
  border-radius: var(--r-sm);
}

.composer__drop--over {
  border-color: var(--ac);
  background: var(--ac-soft);
}

.composer__file-input {
  display: none;
}

.composer__chips,
.composer__problems {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.composer__chip {
  display: inline-flex;
  align-items: baseline;
  gap: 8px;
  max-width: 100%;
  padding: 4px 6px 4px 10px;
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  background: var(--bg);
  font-size: 13px;
}

.composer__chip-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.composer__chip small {
  line-height: inherit;
}

.composer__chip-remove {
  border: 0;
  background: none;
  color: var(--tx2);
  font-size: 16px;
  line-height: 1;
  cursor: pointer;
}

.composer__chip-remove:hover {
  color: var(--bad);
}

.composer__problems {
  flex-direction: column;
  color: var(--bad);
  font-size: 13px;
}

@media (max-width: 480px) {
  .composer__textarea {
    min-height: 150px;
  }

  .composer__shortcut {
    display: none;
  }
}
.composer__mention {
  position: relative;
}

.composer__suggestions {
  position: absolute;
  left: 0;
  right: 0;
  top: calc(100% + 4px);
  z-index: 5;
  margin: 0;
  padding: 4px;
  list-style: none;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
}

.composer__suggestions li {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 10px;
  border-radius: var(--r-sm);
  font-size: var(--t-sm);
  cursor: pointer;
}

.composer__suggestions li[aria-selected='true'],
.composer__suggestions li:hover {
  background: var(--s3);
}

.composer__suggestions small {
  color: var(--tx2);
  font-size: var(--t-xs);
}
</style>
