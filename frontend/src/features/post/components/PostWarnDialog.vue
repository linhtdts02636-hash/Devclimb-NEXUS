<script setup>
import { computed, ref, watch } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { describeApiError } from '../../../config/apiClient'
import { warnMember } from '../../community/communityApi'
import { mentionsToPlainText } from '../mentions'

const props = defineProps({
  communityName: { type: String, required: true },
  // Bài bị báo cáo; null nghĩa là hộp thoại đóng.
  post: { type: Object, default: null },
})

const emit = defineEmits(['close', 'warned'])

const DEFAULT_DURATION_DAYS = 90

const content = ref('')
const durationDays = ref(DEFAULT_DURATION_DAYS)
const busy = ref(false)
const errorMessage = ref('')

const authorName = computed(() => props.post?.author?.name?.trim() || 'this member')

watch(
  () => props.post,
  () => {
    content.value = ''
    durationDays.value = DEFAULT_DURATION_DAYS
    errorMessage.value = ''
  },
)

function close() {
  if (!busy.value) emit('close')
}

async function submit() {
  if (busy.value) return
  if (!content.value.trim()) {
    errorMessage.value = 'Write the reason for the warning.'
    return
  }
  busy.value = true
  errorMessage.value = ''
  try {
    const result = await warnMember(props.communityName, props.post.author.userId, {
      content: content.value.trim(),
      durationDays: Number(durationDays.value),
      postId: props.post.id,
    })
    emit(
      'warned',
      result.banned
        ? `${authorName.value} was banned: ${result.activeWarns} warnings, limit ${result.maxWarns}.`
        : `${authorName.value} warned (${result.activeWarns} of ${result.maxWarns} allowed).`,
    )
    emit('close')
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <BaseModal :open="Boolean(post)" title="Warn author" size="sm" :close-on-backdrop="!busy" @update:open="(open) => !open && close()">
    <form id="post-warn-form" class="warn-form" @submit.prevent="submit">
      <p class="warn-form__post">
        Warning <strong>{{ authorName }}</strong> for
        <q>{{ post?.title || mentionsToPlainText(post?.content ?? '') }}</q>
      </p>
      <label for="post-warn-content">Reason</label>
      <textarea id="post-warn-content" v-model="content" maxlength="1000" rows="3" placeholder="Reason for the warning" :disabled="busy"></textarea>
      <label for="post-warn-days">Expires after (days)</label>
      <input id="post-warn-days" v-model="durationDays" type="number" min="1" max="365" :disabled="busy" />
      <p v-if="errorMessage" class="warn-form__error" role="alert">{{ errorMessage }}</p>
    </form>

    <template #footer>
      <button type="button" class="btn" :disabled="busy" @click="close">Cancel</button>
      <button type="submit" form="post-warn-form" class="btn btn--danger" :disabled="busy">
        <span v-if="busy" class="spinner" aria-hidden="true"></span>
        {{ busy ? 'Sending…' : 'Send warning' }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.warn-form {
  display: grid;
  gap: var(--s-2);
}

.warn-form__post {
  margin-bottom: var(--s-2);
  font-size: var(--t-sm);
  color: var(--tx2);
  overflow-wrap: anywhere;
}

.warn-form__post strong {
  color: var(--tx);
}

.warn-form label {
  font-size: var(--t-sm);
  font-weight: 500;
}

.warn-form textarea,
.warn-form input {
  box-sizing: border-box;
  width: 100%;
  padding: var(--s-2) var(--s-3);
  font: inherit;
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.warn-form textarea {
  resize: vertical;
}

.warn-form__error {
  font-size: var(--t-sm);
  color: var(--bad);
}
</style>
