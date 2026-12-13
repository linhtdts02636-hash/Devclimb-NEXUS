<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import PostCard from '../../components/common/PostCard.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import PostComposerModal from '../../features/post/components/PostComposerModal.vue'
import { getPost } from '../../features/post/postApi'
import { useAuthStore } from '../../stores/authStore'

const route = useRoute()
const authStore = useAuthStore()
const post = ref(null)
const isLoading = ref(true)
const errorMessage = ref('')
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
      @edit="handleEdit"
    />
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
</style>
