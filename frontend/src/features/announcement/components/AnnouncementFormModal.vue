<script setup>
import { computed, reactive, ref, watch } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import RichTextEditor from '../../../components/common/RichTextEditor.vue'
import { commentToEditorHtml, isCommentEmpty } from '../../comment/commentContent'
import { ANNOUNCEMENT_TYPES } from '../announcementTypes'
import AnnouncementTypeBadge from './AnnouncementTypeBadge.vue'

const MAXIMUM_TITLE_LENGTH = 255
const MAXIMUM_CONTENT_LENGTH = 10000

const props = defineProps({
  open: { type: Boolean, default: false },
  announcement: { type: Object, default: null },
  saving: { type: Boolean, default: false },
  error: { type: String, default: '' },
})

const emit = defineEmits(['update:open', 'close', 'submit'])

const title = ref('')
const content = ref('')
const type = ref('GENERAL')
const published = ref(true)
const errors = reactive({ title: '', content: '' })

const isEditing = computed(() => Boolean(props.announcement?.id))
const modalTitle = computed(() => (isEditing.value ? 'Edit announcement' : 'New announcement'))
const submitLabel = computed(() => {
  if (isEditing.value) return 'Save changes'
  return published.value ? 'Publish announcement' : 'Save draft'
})
const titleLength = computed(() => Array.from(title.value).length)

watch(
  () => props.open,
  (open) => {
    if (!open) return
    title.value = props.announcement?.title ?? ''
    // Thông báo cũ là chữ thuần nên đổi sang HTML khi nạp vào trình soạn thảo.
    content.value = props.announcement?.content ? commentToEditorHtml(props.announcement.content) : ''
    type.value = props.announcement?.type ?? 'GENERAL'
    published.value = props.announcement?.published ?? true
    errors.title = ''
    errors.content = ''
  },
  { immediate: true },
)

function validate() {
  const trimmedTitle = title.value.trim()
  errors.title = ''
  errors.content = ''

  if (!trimmedTitle) {
    errors.title = 'Title is required.'
  } else if (Array.from(trimmedTitle).length > MAXIMUM_TITLE_LENGTH) {
    errors.title = `Title must be ${MAXIMUM_TITLE_LENGTH} characters or fewer.`
  }
  if (isCommentEmpty(content.value)) {
    errors.content = 'Write the announcement content.'
  } else if (content.value.trim().length > MAXIMUM_CONTENT_LENGTH) {
    errors.content = `Content must be ${MAXIMUM_CONTENT_LENGTH} characters or fewer.`
  }
  return !errors.title && !errors.content
}

function submit() {
  if (props.saving || !validate()) return
  emit('submit', {
    title: title.value.trim(),
    content: content.value.trim(),
    type: type.value,
    published: published.value,
  })
}

function close() {
  if (!props.saving) emit('close')
}
</script>

<template>
  <BaseModal
    :open="open"
    size="lg"
    :title="modalTitle"
    :close-disabled="saving"
    @update:open="emit('update:open', $event)"
    @close="close"
  >
    <form class="form" novalidate @submit.prevent="submit">
      <p v-if="error" class="form-error" role="alert">{{ error }}</p>

      <label class="field" for="announcement-title">
        <span class="field-label">Title</span>
        <input
          id="announcement-title"
          v-model="title"
          class="input"
          type="text"
          maxlength="255"
          placeholder="e.g. New contest scoring is live"
          data-autofocus
          :aria-invalid="Boolean(errors.title)"
        />
        <span class="field-hint" :class="{ 'is-error': errors.title }">
          {{ errors.title || `${titleLength} / ${MAXIMUM_TITLE_LENGTH} characters` }}
        </span>
      </label>

      <div class="field">
        <span class="field-label">Content</span>
        <RichTextEditor
          v-model="content"
          type="announcement"
          placeholder="What changed and why it matters..."
          default-mode="rich"
          :enable-post-tags="false"
        />
        <span v-if="errors.content" class="field-hint is-error">{{ errors.content }}</span>
      </div>

      <div class="field">
        <label class="field-label" for="announcement-type">Type</label>
        <div class="type-row">
          <select id="announcement-type" v-model="type" class="select">
            <option v-for="option in ANNOUNCEMENT_TYPES" :key="option.value" :value="option.value">
              {{ option.label }}
            </option>
          </select>
          <AnnouncementTypeBadge :type="type" />
        </div>
      </div>

      <label class="publish-field" for="announcement-published">
        <input id="announcement-published" v-model="published" type="checkbox" class="publish-check" />
        <span class="publish-copy">
          <span class="field-label">Published</span>
          <span class="field-hint">
            Uncheck to hide this announcement from users and keep it as a draft.
          </span>
        </span>
      </label>

      <p v-if="isEditing" class="edit-note">Editing resets the 7-day ribbon window.</p>
    </form>

    <template #footer>
      <button type="button" class="btn" :disabled="saving" @click="close">Cancel</button>
      <button type="button" class="btn p" :disabled="saving" @click="submit">
        <span v-if="saving" class="spinner" aria-hidden="true"></span>
        {{ saving ? 'Saving…' : submitLabel }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.form {
  display: flex;
  flex-direction: column;
  gap: var(--s-4);
}

.form-error {
  padding: var(--s-3) var(--s-4);
  border: 1px solid color-mix(in srgb, var(--bad) 30%, transparent);
  border-radius: var(--r-sm);
  background: color-mix(in srgb, var(--bad) 9%, transparent);
  color: var(--bad);
  font-size: var(--t-sm);
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-label {
  color: var(--tx2);
  font: 500 10px / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.input,
.select {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  background: var(--bg);
  color: var(--tx);
  font: 400 var(--t-sm) / 1.5 var(--f-head);
  outline: none;
  transition: border-color 0.15s var(--ease), box-shadow 0.15s var(--ease);
}

.input:focus,
.select:focus {
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.input[aria-invalid='true'] {
  border-color: var(--bad);
}

.field-hint {
  color: var(--tx3);
  font: 400 11px / 1.4 var(--f-mono);
}

.field-hint.is-error {
  color: var(--bad);
}

.type-row {
  display: flex;
  align-items: center;
  gap: var(--s-3);
}

.select {
  max-width: 240px;
  cursor: pointer;
}

.publish-field {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 12px;
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  background: var(--bg);
  cursor: pointer;
}

.publish-check {
  width: 16px;
  height: 16px;
  margin-top: 2px;
  flex: none;
  accent-color: var(--ac);
  cursor: pointer;
}

.publish-copy {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.edit-note {
  color: var(--tx2);
  font-size: var(--t-xs);
}
</style>
