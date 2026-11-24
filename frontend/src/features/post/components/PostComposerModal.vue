<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { createPost, createPuzzlePost, updatePost } from '../postApi'
import { describeApiError } from '../../../config/apiClient'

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
})

const emit = defineEmits(['update:open', 'created', 'updated'])

const title = ref('')
const content = ref('')
const error = ref('')
const submitting = ref(false)
const titleInputRef = ref(null)
const textareaRef = ref(null)

const isEditing = computed(() => Number.isInteger(props.post?.id))
const hasCommunityTarget = computed(() => Number.isInteger(props.communityId) && props.communityId > 0)
const hasPuzzleTarget = computed(() => Number.isInteger(props.puzzleId) && props.puzzleId > 0)
const trimmedTitle = computed(() => title.value.trim())
const trimmedContent = computed(() => content.value.trim())
const canSubmit = computed(() => {
  if (submitting.value || trimmedContent.value.length === 0) {
    return false
  }

  if (isEditing.value) {
    return true
  }

  return hasCommunityTarget.value || hasPuzzleTarget.value
})

function resetForm() {
  title.value = ''
  content.value = ''
  error.value = ''
  submitting.value = false
}

function syncFields() {
  resetForm()
  title.value = props.post?.title || ''
  content.value = props.post?.content || ''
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
        content: trimmedContent.value,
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
    const post = hasPuzzleTarget.value
      ? await createPuzzlePost(props.puzzleId, {
          title: trimmedTitle.value,
          content: trimmedContent.value,
        })
      : await createPost(props.communityId, {
          title: trimmedTitle.value,
          content: trimmedContent.value,
        })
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
          Edit the title and content. Posts have no images.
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
        <textarea
          id="post-content"
          ref="textareaRef"
          v-model="content"
          class="composer__textarea"
          placeholder="What's on your mind?"
          :aria-invalid="Boolean(error)"
          @input="error = ''"
          @keydown.ctrl.enter.prevent="submit"
          @keydown.meta.enter.prevent="submit"
        ></textarea>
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

@media (max-width: 480px) {
  .composer__textarea {
    min-height: 150px;
  }

  .composer__shortcut {
    display: none;
  }
}
</style>
