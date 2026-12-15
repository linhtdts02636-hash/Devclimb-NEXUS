// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'
import PinnedPosts from '../PinnedPosts.vue'

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: vi.fn() }),
}))

// Kiểm thử PinnedPosts: hiển thị HTML đã làm sạch cho bài viết đa dạng thức và giữ MentionText cho bài văn bản thường.
describe('PinnedPosts', () => {
  it('hiển thị nội dung rich HTML đã sanitize và cắt thẻ HTML ở tiêu đề thay thế', async () => {
    const wrapper = mount(PinnedPosts, {
      props: {
        posts: [
          {
            id: 1,
            title: '',
            content: '<p>Hello <strong>DevClimb</strong><script>alert(1)</script></p>',
            author: { name: 'Linh', role: null },
          },
        ],
      },
      global: {
        stubs: {
          PostImages: true,
          PostFiles: true,
        },
      },
    })

    expect(wrapper.find('.head .title').text()).toBe('Hello DevClimb alert(1)')
    expect(wrapper.find('.head .title').text()).not.toContain('<p>')

    await wrapper.find('.head').trigger('click')
    const richBody = wrapper.find('.body .rich-content')
    expect(richBody.exists()).toBe(true)
    expect(richBody.html()).toContain('<strong>DevClimb</strong>')
    expect(richBody.html()).not.toContain('<script>')
    expect(richBody.text()).not.toContain('<p>')
  })

  it('vẫn hiển thị bài viết văn bản thường bằng MentionText', async () => {
    const wrapper = mount(PinnedPosts, {
      props: {
        posts: [
          {
            id: 2,
            title: 'Plain title',
            content: 'Plain pinned message',
            author: { name: 'An', role: null },
          },
        ],
      },
      global: {
        stubs: {
          PostImages: true,
          PostFiles: true,
        },
      },
    })

    await wrapper.find('.head').trigger('click')
    expect(wrapper.find('.body .rich-content').exists()).toBe(false)
    expect(wrapper.find('.body p.text').text()).toBe('Plain pinned message')
  })
})
