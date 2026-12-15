import { ref, watch } from 'vue'
import { fetchMembers } from '../community/communityApi'

// Tải thành viên cộng đồng để ô soạn comment gợi ý @mention; lỗi (không phải thành viên, mạng) thì bỏ trống, comment vẫn viết được.
export function useCommentMembers(communityNameSource) {
  const members = ref([])
  let requestId = 0

  watch(
    communityNameSource,
    async (name) => {
      const token = ++requestId
      members.value = []
      if (!name) return
      try {
        const list = await fetchMembers(name)
        if (token === requestId && Array.isArray(list)) members.value = list
      } catch {
        // Gợi ý mention chỉ là tiện ích, không chặn việc bình luận.
      }
    },
    { immediate: true },
  )

  return members
}
