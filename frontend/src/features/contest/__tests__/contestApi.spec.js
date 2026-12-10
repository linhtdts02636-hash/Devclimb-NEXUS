import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchContests } from '../contestApi'
import { apiClient } from '../../../config/apiClient'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
    patch: vi.fn(),
  },
}))

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('contestApi', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('fetchContests requests paginated global contests when communityId is omitted', async () => {
    const page = { contests: [], hasMore: false }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await fetchContests({ page: 1, size: 6 })

    expect(apiClient.get).toHaveBeenCalledWith('/contests', { params: { page: 1, size: 6 } })
    expect(result).toEqual(page)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('fetchContests includes communityId when provided', async () => {
    const page = { contests: [{ id: 3 }], hasMore: true }
    apiClient.get.mockResolvedValue({ data: page })

    const result = await fetchContests({ communityId: 10, page: 0, size: 6 })

    expect(apiClient.get).toHaveBeenCalledWith('/contests', { params: { communityId: 10, page: 0, size: 6 } })
    expect(result).toEqual(page)
  })
})
