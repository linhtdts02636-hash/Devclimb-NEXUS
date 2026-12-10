// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  warnMember: vi.fn(),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../../community/communityApi', () => ({
  warnMember: mocks.warnMember,
}))

import PostWarnDialog from '../PostWarnDialog.vue'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('PostWarnDialog', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  const samplePost = { id: 12, title: 'Spam post', author: { userId: 7, name: 'Bob' } }

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('báo lỗi khi lý do cảnh cáo bị bỏ trống', async () => {
    const wrapper = mount(PostWarnDialog, {
      props: { communityName: 'algo', post: samplePost },
      global: { stubs: { BaseModal: { template: '<div><slot /><slot name="footer" /></div>' } } },
    })

    await wrapper.find('form').trigger('submit')
    expect(wrapper.find('[role="alert"]').text()).toBe('Write the reason for the warning.')
    expect(mocks.warnMember).not.toHaveBeenCalled()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('gửi cảnh cáo thành công và phát thông báo kèm sự kiện close', async () => {
    mocks.warnMember.mockResolvedValue({ activeWarns: 3, maxWarns: 3, banned: true })
    const wrapper = mount(PostWarnDialog, {
      props: { communityName: 'algo', post: samplePost },
      global: { stubs: { BaseModal: { template: '<div><slot /><slot name="footer" /></div>' } } },
    })

    await wrapper.find('#post-warn-content').setValue('  Repeated spam  ')
    await wrapper.find('#post-warn-days').setValue('30')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mocks.warnMember).toHaveBeenCalledWith('algo', 7, {
      content: 'Repeated spam',
      durationDays: 30,
      postId: 12,
    })
    expect(wrapper.emitted('warned')?.[0][0]).toContain('Bob was banned')
    expect(wrapper.emitted('close')).toBeTruthy()
  })
})
