import { beforeEach, describe, expect, it, vi } from 'vitest'

const get = vi.fn()
// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({ apiClient: { get } }))

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('exploreCommunities', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => get.mockReset().mockResolvedValue({ data: { items: [] } }))

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('sends each tag as its own ctag param so a comma stays inside the tag', async () => {
    const { exploreCommunities } = await import('../communityApi')
    await exploreCommunities({ query: 'code', tags: ['a,b', 'c'], sort: 'newest', page: 2, size: 12 })
    const params = get.mock.calls[0][1].params
    expect(params.getAll('ctag')).toEqual(['a,b', 'c'])
    expect(params.get('q')).toBe('code')
    expect(params.get('sort')).toBe('newest')
    expect(params.get('page')).toBe('2')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('omits q and ctag when empty', async () => {
    const { exploreCommunities } = await import('../communityApi')
    await exploreCommunities({})
    const params = get.mock.calls[0][1].params
    expect(params.has('q')).toBe(false)
    expect(params.has('ctag')).toBe(false)
  })
})
