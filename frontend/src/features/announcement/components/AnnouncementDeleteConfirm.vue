<script setup>
import BaseModal from '../../../components/common/BaseModal.vue'

// Hộp thoại cảnh báo trước khi xóa cứng; dùng chung cho mọi nút xóa trong changelog.
defineProps({
  open: { type: Boolean, default: false },
  announcement: { type: Object, default: null },
  deleting: { type: Boolean, default: false },
  error: { type: String, default: '' },
})

const emit = defineEmits(['close', 'confirm'])
</script>

<template>
  <BaseModal
    :open="open"
    size="sm"
    title="Delete announcement"
    :close-disabled="deleting"
    @close="emit('close')"
  >
    <p class="confirm-copy">
      This permanently deletes
      <strong>{{ announcement?.title }}</strong>
      and its history. This action can’t be undone.
    </p>
    <p v-if="error" class="confirm-error" role="alert">{{ error }}</p>

    <template #footer>
      <button type="button" class="btn" :disabled="deleting" @click="emit('close')">Cancel</button>
      <button
        type="button"
        class="btn btn--danger"
        :disabled="deleting"
        @click="emit('confirm')"
      >
        {{ deleting ? 'Deleting…' : 'Delete' }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.confirm-copy {
  color: var(--tx2);
  font-size: var(--t-sm);
  line-height: 1.6;
}

.confirm-copy strong {
  color: var(--tx);
  font-weight: 600;
}

.confirm-error {
  margin-top: var(--s-3);
  padding: 10px 12px;
  border: 1px solid color-mix(in srgb, var(--bad) 30%, transparent);
  border-radius: var(--r-sm);
  background: color-mix(in srgb, var(--bad) 8%, transparent);
  color: var(--bad);
  font-size: var(--t-xs);
}

.btn--danger {
  border-color: color-mix(in srgb, var(--bad) 40%, transparent);
  background: var(--bad);
  color: #fff;
}

.btn--danger:hover:not(:disabled) {
  background: color-mix(in srgb, var(--bad) 85%, #000);
}

.btn--danger:disabled {
  opacity: 0.6;
}
</style>
