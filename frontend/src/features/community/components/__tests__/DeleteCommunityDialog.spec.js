// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import DeleteCommunityDialog from '../DeleteCommunityDialog.vue'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('DeleteCommunityDialog', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    HTMLDialogElement.prototype.showModal = vi.fn()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('chỉ bật nút xoá khi đã tick xác nhận và gõ đúng tên cộng đồng', async () => {
    const wrapper = mount(DeleteCommunityDialog, {
      props: { communityName: 'algo-club' },
    })

    const deleteButton = wrapper.find('button.danger')
    expect(deleteButton.attributes('disabled')).toBeDefined()

    await wrapper.find('input[type="checkbox"]').setValue(true)
    await wrapper.find('input[type="text"]').setValue('wrong')
    expect(deleteButton.attributes('disabled')).toBeDefined()

    await wrapper.find('input[type="text"]').setValue('algo-club')
    expect(deleteButton.attributes('disabled')).toBeUndefined()

    await deleteButton.trigger('click')
    expect(wrapper.emitted('confirm')).toEqual([['algo-club']])
  })
})
