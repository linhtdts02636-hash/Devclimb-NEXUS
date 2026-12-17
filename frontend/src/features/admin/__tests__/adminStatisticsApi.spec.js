import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fetchAdminStatistics } from '../adminStatisticsApi'
import { apiClient } from '../../../config/apiClient'

vi.mock('../../../config/apiClient', () => ({
  apiClient: {
    get: vi.fn(),
  },
}))

// Kiểm tra apiClient chỉ gửi from/to khi range được chọn;
// khi không truyền range, backend áp dụng mặc định 30 ngày.
describe('adminStatisticsApi', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('omits date params when no range is supplied', async () => {
    const statistics = { users: { total: 8 } }
    apiClient.get.mockResolvedValue({ data: statistics })

    const result = await fetchAdminStatistics()

    expect(apiClient.get).toHaveBeenCalledWith('/admin/statistics', { params: {} })
    expect(result).toEqual(statistics)
  })

  it('sends both dates for a selected range', async () => {
    apiClient.get.mockResolvedValue({ data: { users: { total: 0 } } })

    await fetchAdminStatistics({ from: '2026-11-03', to: '2026-12-02' })

    expect(apiClient.get).toHaveBeenCalledWith('/admin/statistics', {
      params: { from: '2026-11-03', to: '2026-12-02' },
    })
  })
})
