// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import PostList from '../PostList.vue'
import PostCard from '../../../../components/common/PostCard.vue'

// Bài viết mẫu dùng cho các test render danh sách.
const post = {
  id: 1,
  author: { name: 'Hung', userId: 9, imageUrl: '/a.png', role: null },
  title: 'Hello world',
  content: 'First post',
  createdAt: '2026-11-01T10:00:00Z',
  updatedAt: null,
  images: [],
  files: [],
  reaction: { upvotes: 0, downvotes: 0, myReaction: null },
}

// Helper mount component PostList với props tùy chọn.
// PostCard được stub để tránh render toàn bộ template con (Avatar, MentionText, Reaction...).
function mountList(overrides = {}) {
  return mount(PostList, {
    props: {
      posts: [post],
      loading: false,
      error: '',
      currentUserId: null,
      canRemoveOthers: false,
      canPin: false,
      canWarn: false,
      images: [],
      ...overrides,
    },
    global: {
      stubs: {
        PostCard: {
          template:
            '<div class="stub-post-card"><slot name="edit" /><slot name="delete" /><slot name="pin" /><slot name="warn" /></div>',
          props: ['post', 'images', 'files', 'current-user-id', 'can-remove-others', 'can-pin', 'can-warn'],
          emits: ['edit', 'delete', 'pin', 'warn'],
        },
      },
    },
  })
}

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('PostList', () => {
  // Trạng thái loading: hiển thị skeleton, aria-busy=true, thông báo "Loading posts…".
  it('loading hiển thị skeleton và aria-busy', () => {
    const wrapper = mountList({ loading: true })
    expect(wrapper.find('.post-list').attributes('aria-busy')).toBe('true')
    expect(wrapper.findAll('.post-skeleton')).toHaveLength(3)
    expect(wrapper.text()).toContain('Loading posts…')
  })

  // Trạng thái lỗi: hiển thị thông báo lỗi và nút "Try again" phát sinh sự kiện retry.
  it('lỗi hiển thị trạng thái lỗi và nút Try again phát sinh retry', () => {
    const wrapper = mountList({ error: 'Network down' })
    expect(wrapper.find('.post-state--error').exists()).toBe(true)
    expect(wrapper.text()).toContain("Couldn't load posts")
    wrapper.find('button.btn').trigger('click')
    expect(wrapper.emitted('retry')).toHaveLength(1)
  })

  // Trạng thái trống: hiển thị thông báo "No posts yet".
  it('trống hiển thị trạng thái trống', () => {
    const wrapper = mountList({ posts: [] })
    expect(wrapper.find('.post-state--empty').exists()).toBe(true)
    expect(wrapper.text()).toContain('No posts yet')
  })

  // Render PostCard cho mỗi bài và forward sự kiện edit/delete/pin/warn lên cha.
  it('render PostCard cho mỗi bài và forward sự kiện', async () => {
    const wrapper = mountList()
    expect(wrapper.findComponent(PostCard).exists()).toBe(true)
    expect(wrapper.findComponent(PostCard).props('post')).toEqual(post)

    wrapper.findComponent(PostCard).vm.$emit('edit', post)
    expect(wrapper.emitted('edit')).toEqual([[post]])

    wrapper.findComponent(PostCard).vm.$emit('delete', post)
    expect(wrapper.emitted('delete')).toEqual([[post]])
  })

  // Truyền prop images từ cha khi bài viết không có images của riêng nó.
  it('truyền images từ prop cha khi bài không có images', () => {
    const wrapper = mountList({ images: [{ src: 'x.png', alt: 'x' }] })
    const card = wrapper.findComponent(PostCard)
    expect(card.props('images')).toEqual([{ src: 'x.png', alt: 'x' }])
  })

  // Khi không có bài và không lỗi: không render PostCard, không có trạng thái lỗi, aria-busy=false.
  it('không render gì ngoài trạng thái khi không có bài và không lỗi', () => {
    const wrapper = mountList({ posts: [] })
    expect(wrapper.findAllComponents(PostCard)).toHaveLength(0)
    expect(wrapper.find('.post-state--error').exists()).toBe(false)
    expect(wrapper.find('.post-list').attributes('aria-busy')).toBe('false')
  })
})
