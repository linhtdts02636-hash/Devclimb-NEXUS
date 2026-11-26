// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import DeleteCommunityDialog from '../DeleteCommunityDialog.vue'

describe('DeleteCommunityDialog', () => {
  beforeEach(() => {
    HTMLDialogElement.prototype.showModal = vi.fn()
  })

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
