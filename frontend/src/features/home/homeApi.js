import { apiClient } from '../../config/apiClient'

// Lấy batch đề xuất từ backend theo seed, kích thước batch và danh sách id đã xem.
export async function fetchHomeFeed({
  seed = null,
  seenPostIds = [],
  seenPuzzleIds = [],
  seenUserIds = [],
  seenCommunityIds = [],
  batchSize = 25,
  debug = false,
} = {}) {
  const { data } = await apiClient.post('/home/feed', {
    seed,
    seenPostIds,
    seenPuzzleIds,
    seenUserIds,
    seenCommunityIds,
    batchSize,
    debug,
  })
  return data
}

// Lấy dữ liệu thanh bên phải trang Home (cuộc thi sắp tới và thẻ thịnh hành).
export async function fetchHomeSidebar() {
  const { data } = await apiClient.get('/home/sidebar')
  return data
}

// Tìm bài viết cộng đồng theo chữ và tag (AND). Trả về { posts: [{ post, communityName, communityImageUrl, tags }], nextCursor }.
export async function searchPosts({ text = '', tags = [], before = null, limit = 20 } = {}) {
  // Mỗi tag là một tham số tag riêng (?tag=a&tag=b) để axios không đổi tên thành tag[].
  const params = new URLSearchParams()
  if (text) params.set('q', text)
  tags.forEach((tag) => params.append('tag', tag))
  if (before) params.set('before', String(before))
  params.set('limit', String(limit))
  const { data } = await apiClient.get('/posts/search', { params })
  return data
}
