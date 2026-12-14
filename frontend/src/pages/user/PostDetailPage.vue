<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import PostCard from '../../components/common/PostCard.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import { mentionsToPlainText } from '../../features/post/mentions'
import PostComposerModal from '../../features/post/components/PostComposerModal.vue'
import { getPost } from '../../features/post/postApi'
import ReportDialog from '../../features/report/components/ReportDialog.vue'
import { useAuthStore } from '../../stores/authStore'

const route = useRoute()
const authStore = useAuthStore()
const post = ref(null)
const isLoading = ref(true)
const errorMessage = ref('')
// Đối tượng đang báo cáo: { type, id, label }, null nghĩa là hộp thoại đóng.
const reportTarget = ref(null)
const toast = ref('')
let toastTimer = null

function reportPost() {
  reportTarget.value = { type: 'POST', id: post.value.id, label: post.value.title || mentionsToPlainText(post.value.content ?? '') }
}

function showToast(message) {
  toast.value = message
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toast.value = ''
  }, 4000)
}

onBeforeUnmount(() => {
  if (toastTimer) window.clearTimeout(toastTimer)
})

const composerOpen = ref(false)
const editingPost = ref(null)

function handleEdit(targetPost) {
  editingPost.value = targetPost
  composerOpen.value = true
}

function handleUpdated(updated) {
  if (!post.value) return
  post.value = { ...post.value, ...updated }
}

onMounted(async () => {
  try {
    post.value = await getPost(route.params.postId)
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    isLoading.value = false
  }
})
</script>

<template>
  <UserNavbar />
  <main class="page">
    <RouterLink class="back" :to="`/community/${route.params.name}`">← c/{{ route.params.name }}</RouterLink>
    <p v-if="isLoading" class="state" aria-busy="true">Loading…</p>
    <p v-else-if="errorMessage" class="state error" role="alert">{{ errorMessage }}</p>
    <PostCard
      v-else
      :post="post"
      :images="post.images ?? []"
      :files="post.files ?? []"
      :tags="post.tags ?? []"
      :current-user-id="authStore.profile?.id ?? null"
      can-report
      @report="reportPost"
      @edit="handleEdit"
    />
    <ReportDialog :target="reportTarget" @close="reportTarget = null" @reported="showToast" />
    <Transition name="toast">
      <div v-if="toast" class="toast" role="status">{{ toast }}</div>
    </Transition>
  </main>

  <PostComposerModal
    v-model:open="composerOpen"
    :post="editingPost"
    @updated="handleUpdated"
  />
</template>

<style scoped>
.page {
  max-width: 720px;
  margin: 0 auto;
  padding: var(--s-6) var(--s-4);
  display: grid;
  gap: var(--s-4);
}

.back {
  font-size: var(--t-sm);
  color: var(--tx2);
}

.back:hover {
  color: var(--tx);
}

.state {
  color: var(--tx2);
  font-size: var(--t-sm);
}

.state.error {
  color: var(--bad);
}

.toast {
  position: fixed;
  right: var(--s-5);
  bottom: var(--s-5);
  z-index: 60;
  max-width: 360px;
  padding: var(--s-3) var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
  font-size: var(--t-sm);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.25s var(--ease), transform 0.25s var(--ease);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(16px);
}
</style>
