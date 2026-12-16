// @vitest-environment jsdom
import { mount } from '@vue/test-utils'
import { describe, expect, it, vi } from 'vitest'

const pushMock = vi.hoisted(() => vi.fn())
vi.mock('vue-router', () => ({ useRouter: () => ({ push: pushMock }) }))

import PostCard from '../PostCard.vue'

const stubs = {
  Avatar: true,
  PostImages: true,
  PostFiles: true,
  Reaction: true,
  RouterLink: { props: ['to'], template: '<a :href="to"><slot /></a>' },
}

const BASE_POST = {
  id: 1,
  title: 'Sample Post',
  author: { userId: 7, name: 'Alex Thorne', imageUrl: '' },
  createdAt: '2026-12-13T05:00:00Z',
  reaction: { up: 0, down: 0, mine: null },
}

// Kiểm thử PostCard hiển thị cả bài viết thường có @Mention và bài viết rich text có codeblock.
describe('PostCard', () => {
  it('giữ nguyên hiển thị @Mention với bài viết văn bản thường', () => {
    const wrapper = mount(PostCard, {
      props: {
        post: { ...BASE_POST, content: 'Hello @[Alex Thorne](u:7)!' },
        tags: ['review'],
      },
      global: { stubs },
    })

    const mentionLink = wrapper.find('a.mention')
    expect(mentionLink.exists()).toBe(true)
    expect(mentionLink.text()).toBe('@Alex Thorne')
    expect(mentionLink.attributes('href')).toBe('/user/7')
    expect(wrapper.find('.post__tag').text()).toBe('#review')
  })

  it('hiển thị nội dung rich text và codeblock đã lọc XSS', () => {
    const wrapper = mount(PostCard, {
      props: {
        post: {
          ...BASE_POST,
          content: '<p>Look at <strong>this</strong>:</p><pre><code>int x = 42;</code></pre><script>alert(1)</script>',
        },
      },
      global: { stubs },
    })

    const rich = wrapper.find('.rich-content')
    expect(rich.exists()).toBe(true)
    expect(rich.find('strong').text()).toBe('this')
    expect(rich.find('pre code').text()).toBe('int x = 42;')
    expect(rich.html()).not.toContain('<script')
  })

  it('hiển thị mention trong bài viết rich text và điều hướng khi bấm', async () => {
    const wrapper = mount(PostCard, {
      props: {
        post: {
          ...BASE_POST,
          content: '<p>Ping <span class="mention" data-mention="@[Alex Thorne](u:7)">@Alex Thorne</span></p>',
        },
      },
      global: { stubs },
    })

    const mention = wrapper.find('.rich-content a.mention')
    expect(mention.exists()).toBe(true)
    expect(mention.text()).toBe('@Alex Thorne')
    expect(mention.attributes('href')).toBe('/user/7')

    await mention.trigger('click')
    expect(pushMock).toHaveBeenCalledWith('/user/7')
  })

  it('hiển thị hashtag nội tuyến trong nội dung rich HTML và không lặp lại ở cuối bài', () => {
    const wrapper = mount(PostCard, {
      props: {
        post: {
          ...BASE_POST,
          content: '<p>Using <span class="hashtag" data-hashtag="dp">#dp</span> today</p>',
        },
        tags: ['dp'],
      },
      global: { stubs },
    })

    const hashtag = wrapper.find('.rich-content .hashtag')
    expect(hashtag.exists()).toBe(true)
    expect(hashtag.text()).toBe('#dp')
    expect(wrapper.find('.post__tags').exists()).toBe(false)
  })

  it('nút comment chỉ hiện icon và số lượng, không có chữ Comments', async () => {
    const wrapper = mount(PostCard, {
      props: { post: { ...BASE_POST, content: 'x' }, commentCount: 12, showCommentAction: true },
      global: { stubs },
    })

    const button = wrapper.find('.post__comment-btn')
    expect(button.find('svg').exists()).toBe(true)
    expect(button.text()).toBe('12')
    expect(button.attributes('aria-label')).toContain('12')

    await button.trigger('click')
    expect(wrapper.emitted('comment')).toHaveLength(1)
  })
})
