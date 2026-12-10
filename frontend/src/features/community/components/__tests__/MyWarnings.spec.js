// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  fetchMyWarnings: vi.fn(),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../communityApi', () => ({
  fetchMyWarnings: mocks.fetchMyWarnings,
}))

import MyWarnings from '../MyWarnings.vue'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('MyWarnings', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('ẩn hoàn toàn khi không có cảnh cáo hoặc tải thất bại', async () => {
    mocks.fetchMyWarnings.mockResolvedValueOnce([])
    const wrapper = mount(MyWarnings, { props: { communityName: 'algo' } })
    await flushPromises()
    expect(wrapper.find('section').exists()).toBe(false)

    mocks.fetchMyWarnings.mockRejectedValueOnce(new Error('network'))
    await wrapper.setProps({ communityName: 'other' })
    await flushPromises()
    expect(wrapper.find('section').exists()).toBe(false)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('hiển thị danh sách cảnh cáo kèm người cảnh cáo và tiêu đề bài viết', async () => {
    mocks.fetchMyWarnings.mockResolvedValue([
      {
        id: 1,
        content: 'Please stay on topic.',
        warnerName: 'ModAlice',
        postTitle: 'Off-topic rant',
        endDate: '2026-12-31T00:00:00Z',
      },
    ])

    const wrapper = mount(MyWarnings, { props: { communityName: 'algo' } })
    await flushPromises()

    expect(wrapper.text()).toContain('Please stay on topic.')
    expect(wrapper.text()).toContain('ModAlice')
    expect(wrapper.text()).toContain('Off-topic rant')
  })
})
