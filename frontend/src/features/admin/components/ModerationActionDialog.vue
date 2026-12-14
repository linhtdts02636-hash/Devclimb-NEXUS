<script setup>
import { computed, ref, watch } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { describeApiError } from '../../../config/apiClient'
import { VIOLATION_TYPES } from '../adminModerationApi'

const props = defineProps({
  // Đối tượng đang bị xử lý ({ id, name }); null nghĩa là hộp thoại đóng.
  target: { type: Object, default: null },
  // 'warn' | 'ban' | 'delete'
  mode: { type: String, default: 'warn' },
  // Hàm gọi API do trang truyền vào, nhận (target, form) và ném lỗi khi thất bại.
  submitAction: { type: Function, required: true },
})

const emit = defineEmits(['close', 'done'])

const DEFAULT_DURATION_DAYS = 90

const type = ref('OTHER_VIOLATIONS')
const reason = ref('')
const durationDays = ref(DEFAULT_DURATION_DAYS)
const confirmName = ref('')
const busy = ref(false)
const errorMessage = ref('')

const COPY = {
  warn: { title: 'Send warning', submit: 'Send warning', busy: 'Sending…' },
  ban: { title: 'Ban', submit: 'Ban', busy: 'Banning…' },
  delete: { title: 'Delete community', submit: 'Delete forever', busy: 'Deleting…' },
}

const copy = computed(() => COPY[props.mode] ?? COPY.warn)
const targetName = computed(() => props.target?.name?.trim() || 'this item')

watch(
  () => props.target,
  () => {
    type.value = 'OTHER_VIOLATIONS'
    reason.value = ''
    durationDays.value = DEFAULT_DURATION_DAYS
    confirmName.value = ''
    errorMessage.value = ''
  },
)

function close() {
  if (!busy.value) emit('close')
}

async function submit() {
  if (busy.value) return
  if (props.mode === 'delete' && confirmName.value !== props.target.name) {
    errorMessage.value = 'Type the exact name to confirm.'
    return
  }
  if (props.mode !== 'delete' && !reason.value.trim()) {
    errorMessage.value = 'Write the reason.'
    return
  }

  busy.value = true
  errorMessage.value = ''
  try {
    const result = await props.submitAction(props.target, {
      type: type.value,
      reason: reason.value.trim(),
      durationDays: Number(durationDays.value),
      confirmName: confirmName.value,
    })
    emit('done', result)
    emit('close')
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <BaseModal :open="Boolean(target)" :title="copy.title" size="sm" :close-on-backdrop="!busy" @update:open="(open) => !open && close()">
    <form id="moderation-action-form" class="action-form" @submit.prevent="submit">
      <p class="action-form__target">
        <template v-if="mode === 'delete'">
          This permanently deletes <strong>{{ targetName }}</strong> and cannot be undone.
        </template>
        <template v-else>
          {{ mode === 'ban' ? 'Banning' : 'Warning' }} <strong>{{ targetName }}</strong>
        </template>
      </p>

      <template v-if="mode !== 'delete'">
        <label for="moderation-type">Violation</label>
        <select id="moderation-type" v-model="type" class="select-field" :disabled="busy">
          <option v-for="option in VIOLATION_TYPES" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
        <label for="moderation-reason">Reason</label>
        <textarea id="moderation-reason" v-model="reason" maxlength="1000" rows="3" placeholder="Reason" :disabled="busy"></textarea>
      </template>

      <template v-if="mode === 'warn'">
        <label for="moderation-days">Expires after (days)</label>
        <input id="moderation-days" v-model="durationDays" type="number" min="1" max="365" :disabled="busy" />
      </template>

      <template v-if="mode === 'delete'">
        <label for="moderation-confirm">Type <strong>{{ targetName }}</strong> to confirm</label>
        <input id="moderation-confirm" v-model="confirmName" type="text" autocomplete="off" :disabled="busy" />
      </template>

      <p v-if="errorMessage" class="action-form__error" role="alert">{{ errorMessage }}</p>
    </form>

    <template #footer>
      <button type="button" class="btn" :disabled="busy" @click="close">Cancel</button>
      <button type="submit" form="moderation-action-form" class="btn btn--danger" :disabled="busy">
        <span v-if="busy" class="spinner" aria-hidden="true"></span>
        {{ busy ? copy.busy : copy.submit }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.action-form {
  display: grid;
  gap: var(--s-2);
}

.action-form__target {
  margin-bottom: var(--s-2);
  font-size: var(--t-sm);
  color: var(--tx2);
  overflow-wrap: anywhere;
}

.action-form__target strong {
  color: var(--tx);
}

.action-form label {
  font-size: var(--t-sm);
  font-weight: 500;
}

.action-form textarea,
.action-form input {
  box-sizing: border-box;
  width: 100%;
  padding: var(--s-2) var(--s-3);
  font: inherit;
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.action-form select {
  width: 100%;
}

.action-form textarea {
  resize: vertical;
}

.action-form__error {
  font-size: var(--t-sm);
  color: var(--bad);
}
</style>
