<script setup>
import { computed, ref, watch } from 'vue'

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

// Dùng local draft để component cha chỉ nhận giá trị khi submit/cancel.
const draft = ref(props.modelValue)

watch(
  () => props.modelValue,
  (value) => {
    draft.value = value ?? ''
  },
)

const canSubmit = computed(() => draft.value.trim().length > 0)

function onInput(event) {
  draft.value = event.target.value
  emit('update:modelValue', draft.value)
}

function handleSubmit() {
  if (!canSubmit.value) return
  const content = draft.value.trim()
  emit('submit', content)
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

    <textarea
      class="composer__input"
      rows="3"
      :value="draft"
      :placeholder="placeholder"
      :autofocus="autofocus"
      @input="onInput"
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

.composer__input {
  width: 100%;
  min-height: 84px;
  padding: 10px 12px;
  color: var(--tx);
  background: var(--bg);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  resize: vertical;
}

.composer__input:focus {
  outline: 2px solid var(--ac-soft);
  border-color: var(--ac);
}

.composer__actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--s-2);
}
</style>
