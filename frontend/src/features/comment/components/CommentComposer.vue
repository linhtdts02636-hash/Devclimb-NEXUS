<script setup>
import { computed, inject, ref, watch } from 'vue'
import RichTextEditor from '../../../components/common/RichTextEditor.vue'
import { commentToEditorHtml, isCommentEmpty } from '../commentContent'
import { COMMENT_MENTION_KEY } from '../commentMentionKey'

const props = defineProps({
  modelValue: { type: String, default: '' },
  placeholder: { type: String, default: 'Write a comment...' },
  submitLabel: { type: String, default: 'Comment' },
  cancelLabel: { type: String, default: 'Cancel' },
  showCancel: { type: Boolean, default: false },
  replyToName: { type: String, default: '' },
  autofocus: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue', 'submit', 'cancel'])

// Trang cung cấp danh sách thành viên để gõ @ gợi ý; không có thì ô soạn chỉ còn định dạng chữ.
const mention = inject(COMMENT_MENTION_KEY, null)
const mentionMembers = computed(() => mention?.members?.value ?? [])
const currentUserId = computed(() => mention?.currentUserId?.value ?? null)

// Dùng local draft để component cha chỉ nhận giá trị khi submit/cancel; comment cũ là chữ thuần nên đổi sang HTML khi nạp.
const draft = ref(props.modelValue ? commentToEditorHtml(props.modelValue) : '')

watch(
  () => props.modelValue,
  (value) => {
    if (value === draft.value) return
    draft.value = value ? commentToEditorHtml(value) : ''
  },
)

const canSubmit = computed(() => !isCommentEmpty(draft.value))

function onInput(value) {
  draft.value = value
  emit('update:modelValue', value)
}

function handleSubmit() {
  if (!canSubmit.value) return
  emit('submit', draft.value.trim())
  // Nếu cha không điều khiển modelValue (reply/edit composer), tự clear sau submit.
  if (props.modelValue === '') {
    draft.value = ''
  }
}

function handleCancel() {
  emit('cancel')
}
</script>

<template>
  <div class="composer">
    <p v-if="replyToName" class="composer__replying">
      Reply to <span class="composer__target">@{{ replyToName }}</span>
    </p>

    <RichTextEditor
      type="comment"
      :model-value="draft"
      :placeholder="placeholder"
      :mention-members="mentionMembers"
      :current-user-id="currentUserId"
      :enable-post-tags="false"
      @update:model-value="onInput"
    />

    <div class="composer__actions">
      <button
        v-if="showCancel"
        type="button"
        class="btn"
        @click="handleCancel"
      >
        {{ cancelLabel }}
      </button>
      <button
        type="button"
        class="btn p"
        :disabled="!canSubmit"
        @click="handleSubmit"
      >
        {{ submitLabel }}
      </button>
    </div>
  </div>
</template>

<style scoped>
.composer {
  display: grid;
  gap: var(--s-2);
}

.composer__replying {
  margin: 0;
  font-size: var(--t-xs);
  color: var(--tx2);
}

.composer__target {
  color: var(--ac);
  font-weight: 500;
}

.composer__actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--s-2);
}
</style>
