import { beforeEach, describe, expect, it, vi } from 'vitest'

const apiMocks = vi.hoisted(() => ({
  get: vi.fn(),
  post: vi.fn(),
  put: vi.fn(),
  patch: vi.fn(),
  delete: vi.fn(),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../config/apiClient', () => ({
  apiClient: apiMocks,
}))

import {
  banMember,
  changeMaxWarns,
  createCommunity,
  deleteCommunity,
  fetchBannedMembers,
  fetchCommunitiesByIds,
  fetchCommunity,
  fetchMyWarnings,
  fetchOverLimitMembers,
  joinCommunity,
  leaveCommunity,
  unbanMember,
  warnMember,
} from '../communityApi'
import { PERMISSIONS, describePermission } from '../permissions'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('communityApi & permissions', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
    apiMocks.get.mockResolvedValue({ data: [] })
    apiMocks.post.mockResolvedValue({ data: {} })
    apiMocks.put.mockResolvedValue({ data: {} })
    apiMocks.delete.mockResolvedValue({ data: {} })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('gọi đúng endpoint cho các thao tác cộng đồng và kiểm duyệt', async () => {
    await createCommunity({ name: 'algo' })
    expect(apiMocks.post).toHaveBeenCalledWith('/communities', { name: 'algo' })

    expect(await fetchCommunitiesByIds([])).toEqual([])
    expect(apiMocks.get).not.toHaveBeenCalled()

    await fetchCommunitiesByIds([1, 2])
    expect(apiMocks.get).toHaveBeenCalledWith('/communities', { params: { ids: '1,2' } })

    await fetchCommunity('c++')
    expect(apiMocks.get).toHaveBeenCalledWith('/communities/c%2B%2B')

    await deleteCommunity('algo', 'algo')
    expect(apiMocks.delete).toHaveBeenCalledWith('/communities/algo', { data: { confirmName: 'algo' } })

    await joinCommunity('algo')
    expect(apiMocks.post).toHaveBeenCalledWith('/communities/algo/members')

    await leaveCommunity('algo')
    expect(apiMocks.delete).toHaveBeenCalledWith('/communities/algo/members/me')

    await warnMember('algo', 5, { content: 'Spam', durationDays: 30, postId: 9 })
    expect(apiMocks.post).toHaveBeenCalledWith('/communities/algo/members/5/warnings', {
      content: 'Spam',
      durationDays: 30,
      postId: 9,
    })

    await fetchMyWarnings('algo')
    expect(apiMocks.get).toHaveBeenCalledWith('/communities/algo/warnings/mine')

    await banMember('algo', 5)
    expect(apiMocks.post).toHaveBeenCalledWith('/communities/algo/members/5/ban')

    await unbanMember('algo', 5)
    expect(apiMocks.delete).toHaveBeenCalledWith('/communities/algo/members/5/ban')

    await fetchBannedMembers('algo')
    expect(apiMocks.get).toHaveBeenCalledWith('/communities/algo/bans')

    await fetchOverLimitMembers('algo', 2)
    expect(apiMocks.get).toHaveBeenCalledWith('/communities/algo/max-warns/over-limit', { params: { maxWarns: 2 } })

    await changeMaxWarns('algo', { maxWarns: 2, endedWarnIds: [11] })
    expect(apiMocks.put).toHaveBeenCalledWith('/communities/algo/max-warns', { maxWarns: 2, endedWarnIds: [11] })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('mô tả quyền cộng đồng đầy đủ và fallback theo id khi chưa biết', () => {
    expect(PERMISSIONS.length).toBeGreaterThanOrEqual(8)
    expect(describePermission('WARN_MEMBERS')).toBe('Warn members')
    expect(describePermission('UNKNOWN_PERM')).toBe('UNKNOWN_PERM')
  })
})
