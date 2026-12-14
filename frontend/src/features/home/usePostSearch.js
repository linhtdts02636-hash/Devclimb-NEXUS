import { ref } from 'vue'
import { describeApiError } from '../../config/apiClient'
import { searchPosts } from './homeApi'

// Kết quả tìm bài viết cho Home. Mỗi lần search() mới bỏ kết quả của lần gọi cũ đang bay để không ghi đè nhầm.
export function usePostSearch() {
  const posts = ref([])
  const loading = ref(false)
  const loadingMore = ref(false)
  const error = ref('')
  const nextCursor = ref(null)
  let criteria = { text: '', tags: [] }
  let requestNumber = 0

  async function search({ text = '', tags = [] }) {
    const currentRequest = ++requestNumber
    criteria = { text, tags }
    posts.value = []
    nextCursor.value = null
    error.value = ''
    loading.value = true
    loadingMore.value = false
    try {
      const page = await searchPosts({ text, tags })
      if (currentRequest !== requestNumber) return
      posts.value = page.posts ?? []
      nextCursor.value = page.nextCursor ?? null
    } catch (err) {
      if (currentRequest !== requestNumber) return
      error.value = describeApiError(err).message
    } finally {
      if (currentRequest === requestNumber) loading.value = false
    }
  }

  async function loadMore() {
    if (loading.value || loadingMore.value || nextCursor.value == null) return
    const currentRequest = requestNumber
    loadingMore.value = true
    error.value = ''
    try {
      const page = await searchPosts({ ...criteria, before: nextCursor.value })
      if (currentRequest !== requestNumber) return
      posts.value = [...posts.value, ...(page.posts ?? [])]
      nextCursor.value = page.nextCursor ?? null
    } catch (err) {
      if (currentRequest === requestNumber) error.value = describeApiError(err).message
    } finally {
      if (currentRequest === requestNumber) loadingMore.value = false
    }
  }

  // Dùng khi sửa bài ngay trên kết quả tìm kiếm.
  function replacePost(updated) {
    posts.value = posts.value.map((item) =>
      item.post?.id === updated.id ? { ...item, post: { ...item.post, ...updated } } : item,
    )
  }

  return { posts, loading, loadingMore, error, nextCursor, search, loadMore, replacePost }
}
