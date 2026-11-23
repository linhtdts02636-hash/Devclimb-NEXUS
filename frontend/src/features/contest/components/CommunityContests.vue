<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ContestCatalog from '../../../components/common/ContestCatalog.vue'
import { describeApiError } from '../../../config/apiClient'
import { fetchContests } from '../contestApi'

const PAGE_SIZE = 6

const props = defineProps({
  communityId: {
    type: Number,
    default: null,
  },
  editableCommunityName: {
    type: String,
    default: '',
  },
})

const contests = ref([])
const loading = ref(false)
const error = ref('')
const page = ref(0)
const hasMore = ref(false)
const loadingMore = ref(false)
const loadMoreError = ref('')
const contestsEnd = ref(null)

let endObserver = null

// Tải danh sách cuộc thi phân trang của cộng đồng hiện tại từ backend API.
async function loadContests() {
  contests.value = []
  page.value = 0
  hasMore.value = false
  loadMoreError.value = ''
  if (!Number.isInteger(props.communityId)) {
    loading.value = false
    return
  }

  const targetCommunityId = props.communityId
  loading.value = true
  error.value = ''
  try {
    const data = await fetchContests({ communityId: targetCommunityId, page: 0, size: PAGE_SIZE })
    if (props.communityId !== targetCommunityId) return
    contests.value = Array.isArray(data?.contests) ? data.contests : []
    hasMore.value = Boolean(data?.hasMore)
  } catch (requestError) {
    contests.value = []
    error.value = describeApiError(requestError).message
  } finally {
    loading.value = false
  }
}

// Nạp thêm cuộc thi khi người dùng cuộn xuống cuối danh sách.
async function loadMoreContests() {
  if (!hasMore.value || loadingMore.value || loading.value || !Number.isInteger(props.communityId)) {
    return
  }

  const targetCommunityId = props.communityId
  const nextPage = page.value + 1
  loadingMore.value = true
  loadMoreError.value = ''
  try {
    const data = await fetchContests({ communityId: targetCommunityId, page: nextPage, size: PAGE_SIZE })
    if (props.communityId !== targetCommunityId) return
    const nextItems = Array.isArray(data?.contests) ? data.contests : []
    contests.value = [...contests.value, ...nextItems]
    hasMore.value = Boolean(data?.hasMore)
    page.value = nextPage
  } catch (requestError) {
    loadMoreError.value = describeApiError(requestError).message
  } finally {
    loadingMore.value = false
    observeEnd()
  }
}

function observeEnd() {
  endObserver?.disconnect()
  if (contestsEnd.value && !loadMoreError.value) {
    endObserver?.observe(contestsEnd.value)
  }
}

watch(contestsEnd, observeEnd)
watch(() => props.communityId, loadContests, { immediate: true })

onMounted(() => {
  endObserver = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting)) loadMoreContests()
    },
    { rootMargin: '400px' },
  )
  observeEnd()
})

onBeforeUnmount(() => {
  endObserver?.disconnect()
})
</script>

<template>
  <div class="community-contests">
    <ContestCatalog
      :items="contests"
      :columns="1"
      :loading="loading"
      :error="error"
      :editable-community-name="editableCommunityName"
      @retry="loadContests"
    />
    <div v-if="hasMore && !loading && !error" ref="contestsEnd" class="feed-end" aria-hidden="true"></div>
    <p v-if="loadingMore" class="feed-status" role="status">Loading more contests…</p>
    <div v-if="loadMoreError" class="feed-status" role="alert">
      <span>{{ loadMoreError }}</span>
      <button type="button" class="btn" @click="loadMoreContests">Try again</button>
    </div>
  </div>
</template>

<style scoped>
.feed-end {
  height: 1px;
}

.feed-status {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: var(--s-2);
  margin: var(--s-3) 0 0;
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-mono);
}
</style>
