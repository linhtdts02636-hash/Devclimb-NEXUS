<script setup>
import SkeletonCard from '../../../components/common/SkeletonCard.vue'
import { ref, watch } from 'vue'
import SubmissionCard from './SubmissionCard.vue'
import { describeApiError } from '../../../config/apiClient'
import { getPuzzleSubmissions } from '../submissionApi'

const props = defineProps({
  puzzleId: {
    type: Number,
    default: null,
  },
  authReady: {
    type: Promise,
    default: null,
  },
  // Khi có kết quả nộp bài mới từ trang giải puzzle, tải lại danh sách từ backend.
  latestSubmission: {
    type: Object,
    default: null,
  },
})

const emit = defineEmits(['count'])

const submissions = ref([])
const loading = ref(false)
const error = ref('')

let submissionsRequest = 0

// Bỏ qua phản hồi cũ nếu người dùng chuyển puzzle trước khi tải xong lịch sử nộp bài.
async function loadSubmissions() {
  if (!props.puzzleId) {
    submissions.value = []
    loading.value = false
    return
  }
  if (props.authReady && !(await props.authReady)) {
    loading.value = false
    return
  }

  const token = ++submissionsRequest
  loading.value = true
  error.value = ''
  try {
    const data = await getPuzzleSubmissions(props.puzzleId)
    if (token !== submissionsRequest) return
    submissions.value = Array.isArray(data) ? data : []
  } catch (requestError) {
    if (token !== submissionsRequest) return
    error.value = describeApiError(requestError).message
  } finally {
    if (token === submissionsRequest) loading.value = false
  }
}

watch(
  () => submissions.value.length,
  (length) => emit('count', length),
  { immediate: true },
)

watch(() => props.puzzleId, loadSubmissions, { immediate: true })
watch(
  () => props.latestSubmission,
  (nextSubmission) => {
    if (nextSubmission) {
      loadSubmissions()
    }
  },
)
</script>

<template>
  <div class="puzzle-submissions" :aria-busy="loading">
    <div v-if="loading && submissions.length === 0" class="loading-skeleton">
      <SkeletonCard v-for="placeholder in 3" :key="placeholder" height="56px" plain :label="placeholder === 1 ? 'Loading submissions' : ''" />
    </div>

    <div v-else-if="error && submissions.length === 0" class="submissions-state submissions-state--error" role="alert">
      <p>{{ error }}</p>
      <button type="button" class="btn" @click="loadSubmissions">Try again</button>
    </div>

    <div v-else-if="submissions.length === 0" class="submissions-state">
      No submissions yet. Submit your solution to see verdicts here.
    </div>

    <div v-else class="submission-list">
      <SubmissionCard
        v-for="(item, index) in submissions"
        :key="`${item.submittedAt ?? ''}-${index}`"
        :submission="item"
      />
    </div>
  </div>
</template>

<style scoped>
.puzzle-submissions {
  height: 100%;
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: var(--s-4);
  scrollbar-color: var(--line2) transparent;
  scrollbar-width: thin;
}

.puzzle-submissions::-webkit-scrollbar {
  width: 5px;
  height: 5px;
}

.puzzle-submissions::-webkit-scrollbar-thumb {
  background: var(--line2);
  border-radius: 999px;
}

.submissions-state {
  display: grid;
  justify-items: start;
  gap: var(--s-2);
  padding: var(--s-4);
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  font: 400 var(--t-sm) var(--f-head);
}

.submissions-state--error {
  color: var(--bad);
  border-color: color-mix(in srgb, var(--bad) 35%, var(--line2));
}

.submissions-state p {
  margin: 0;
}

.submission-list {
  display: grid;
  min-width: 0;
  gap: var(--s-3);
}

.loading-skeleton {
  display: grid;
  gap: var(--s-2);
}
</style>
