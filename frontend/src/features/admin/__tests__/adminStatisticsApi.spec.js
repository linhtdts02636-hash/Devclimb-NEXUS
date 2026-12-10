import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchAdminStatistics } from '../adminStatisticsApi'
import { apiClient } from '../../../config/apiClient'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
  },
}))

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('adminStatisticsApi', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('omits date params when no range is supplied', async () => {
    const statistics = { users: { total: 8 } }
    apiClient.get.mockResolvedValue({ data: statistics })

    const result = await fetchAdminStatistics()

    expect(apiClient.get).toHaveBeenCalledWith('/admin/statistics', { params: {} })
    expect(result).toEqual(statistics)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('sends both dates for a selected range', async () => {
    apiClient.get.mockResolvedValue({ data: { users: { total: 0 } } })

    await fetchAdminStatistics({ from: '2026-11-03', to: '2026-12-02' })

    expect(apiClient.get).toHaveBeenCalledWith('/admin/statistics', {
      params: { from: '2026-11-03', to: '2026-12-02' },
    })
  })
})
