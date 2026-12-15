<script setup>
import { computed, ref, watch } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { describeApiError } from '../../../config/apiClient'
import { VIOLATION_TYPES } from '../../admin/adminModerationApi'
import { createReport } from '../reportApi'

const props = defineProps({
  // Đối tượng bị báo cáo: { type: 'POST' | 'COMMUNITY' | 'USER', id, label, noun? }; null nghĩa là hộp thoại đóng.
  target: { type: Object, default: null },
})

const emit = defineEmits(['close', 'reported'])

// Khớp giới hạn 500 ký tự ở ReportService.
const MAXIMUM_DESCRIPTION_LENGTH = 500

const TARGET_NAMES = { POST: 'post', COMMUNITY: 'community', USER: 'user' }

const reason = ref('')
const description = ref('')
const busy = ref(false)
const errorMessage = ref('')

// noun cho phép ghi đè tên đối tượng, ví dụ comment cũng báo cáo bằng loại POST.
const targetName = computed(() => props.target?.noun ?? TARGET_NAMES[props.target?.type] ?? 'content')
const tooLong = computed(() => description.value.length > MAXIMUM_DESCRIPTION_LENGTH)
const canSubmit = computed(() => Boolean(reason.value) && !tooLong.value && !busy.value)

watch(
  () => props.target,
  () => {
    reason.value = ''
    description.value = ''
    errorMessage.value = ''
  },
)

function close() {
  if (!busy.value) emit('close')
}

async function submit() {
  if (!canSubmit.value) return
  busy.value = true
  errorMessage.value = ''
  try {
    await createReport({
      targetType: props.target.type,
      targetId: props.target.id,
      type: reason.value,
      description: description.value.trim(),
    })
    emit('reported', 'Report sent. Thank you.')
    emit('close')
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <BaseModal :open="Boolean(target)" :title="`Report ${targetName}`" size="sm" :close-on-backdrop="!busy" @update:open="(open) => !open && close()">
    <form id="report-form" class="report-form" @submit.prevent="submit">
      <p class="report-form__intro">Tell the admins what is wrong. Your report is private: the person you report is not told.</p>
      <p class="report-form__target">
        <span class="report-form__kind">{{ targetName }}</span>
        <span class="report-form__label">{{ target?.label }}</span>
      </p>

      <fieldset class="report-form__reasons" :disabled="busy">
        <legend>Reason</legend>
        <label v-for="option in VIOLATION_TYPES" :key="option.value" class="report-form__option">
          <input v-model="reason" type="radio" name="report-reason" :value="option.value" />
          {{ option.label }}
        </label>
      </fieldset>

      <label for="report-description">Details <span class="report-form__optional">optional</span></label>
      <textarea id="report-description" v-model="description" rows="3" placeholder="What should the admins know?" :disabled="busy"></textarea>
      <p class="report-form__counter" :class="{ 'report-form__counter--over': tooLong }">{{ description.length }} / {{ MAXIMUM_DESCRIPTION_LENGTH }}</p>

      <p v-if="errorMessage" class="report-form__error" role="alert">{{ errorMessage }}</p>
    </form>

    <template #footer>
      <button type="button" class="btn" :disabled="busy" @click="close">Cancel</button>
      <button type="submit" form="report-form" class="btn p" :disabled="!canSubmit">
        <span v-if="busy" class="spinner" aria-hidden="true"></span>
        {{ busy ? 'Sending…' : 'Send report' }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.report-form {
  display: grid;
  gap: var(--s-2);
}

.report-form__intro {
  font-size: var(--t-sm);
  color: var(--tx2);
}

.report-form__target {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  padding: var(--s-3);
  font-size: var(--t-sm);
  background: var(--s2);
  border-radius: var(--r-sm);
  min-width: 0;
}

.report-form__kind {
  padding: 1px var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  background: var(--s3);
  border-radius: 999px;
  text-transform: capitalize;
}

.report-form__label {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.report-form__reasons {
  display: grid;
  gap: 2px;
  margin: 0;
  padding: 0;
  border: 0;
}

.report-form__reasons legend {
  margin-bottom: var(--s-2);
  font-size: var(--t-sm);
  font-weight: 500;
}

.report-form__option {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  height: 36px;
  padding: 0 var(--s-3);
  font-size: var(--t-sm);
  border-radius: var(--r-sm);
  cursor: pointer;
}

.report-form__option:hover,
.report-form__option:has(input:checked) {
  background: var(--s2);
}

.report-form__option input {
  accent-color: var(--ac);
}

.report-form label[for] {
  font-size: var(--t-sm);
  font-weight: 500;
}

.report-form__optional {
  font: 400 11px var(--f-mono);
  color: var(--tx2);
}

.report-form textarea {
  box-sizing: border-box;
  width: 100%;
  padding: var(--s-2) var(--s-3);
  font: inherit;
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  resize: vertical;
}

.report-form__counter {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  text-align: right;
}

.report-form__counter--over,
.report-form__error {
  color: var(--bad);
}

.report-form__error {
  font-size: var(--t-sm);
}
</style>
