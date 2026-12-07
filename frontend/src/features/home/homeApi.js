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
