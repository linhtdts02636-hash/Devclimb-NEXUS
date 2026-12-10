import { beforeEach, describe, expect, it, vi } from 'vitest'
import { getPuzzleSubmissions } from '../submissionApi'
import { apiClient } from '../../../config/apiClient'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
    post: vi.fn(),
  },
}))

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('submissionApi', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('getPuzzleSubmissions requests user submissions for puzzle', async () => {
    const payload = [{ status: 'ACCEPTED', time: 14, submittedAt: '2026-11-23T08:00:00Z', code: 'pass' }]
    apiClient.get.mockResolvedValue({ data: payload })

    const result = await getPuzzleSubmissions(15)

    expect(apiClient.get).toHaveBeenCalledWith('/puzzles/15/submissions')
    expect(result).toEqual(payload)
  })
})
