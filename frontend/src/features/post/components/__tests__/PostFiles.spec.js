// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import PostFiles from '../PostFiles.vue'

describe('PostFiles', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    global.fetch = vi.fn()
    URL.createObjectURL = vi.fn(() => 'blob:mock')
    URL.revokeObjectURL = vi.fn()
    window.open = vi.fn()
  })

  it('ẩn khi không có file và hiển thị tên cùng dung lượng khi có file', () => {
    const empty = mount(PostFiles, { props: { files: [] } })
    expect(empty.find('.post-files').exists()).toBe(false)

    const filled = mount(PostFiles, {
      props: { files: [{ url: 'https://cdn.example.com/notes.pdf', name: 'notes.pdf', size: 2048 }] },
    })
    expect(filled.text()).toContain('notes.pdf')
    expect(filled.text()).toContain('2 KB')
  })

  it('tải blob khi nhấn và fallback mở tab mới nếu fetch lỗi', async () => {
    global.fetch.mockResolvedValueOnce({ ok: true, blob: async () => new Blob(['hi']) })
    const wrapper = mount(PostFiles, {
      props: { files: [{ url: 'https://cdn.example.com/notes.pdf', name: 'notes.pdf', size: 2048 }] },
    })

    await wrapper.find('a.post-file').trigger('click')
    await flushPromises()
    expect(URL.createObjectURL).toHaveBeenCalled()
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:mock')

    global.fetch.mockRejectedValueOnce(new Error('cors'))
    await wrapper.find('a.post-file').trigger('click')
    await flushPromises()
    expect(window.open).toHaveBeenCalledWith('https://cdn.example.com/notes.pdf', '_blank', 'noopener,noreferrer')
  })
})
