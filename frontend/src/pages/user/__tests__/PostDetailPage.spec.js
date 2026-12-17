// @vitest-environment jsdom
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import PostDetailPage from '../PostDetailPage.vue'

const api = vi.hoisted(() => ({
  getPost: vi.fn(),
  getPostComments: vi.fn(),
  getCommentReplies: vi.fn(),
  createPostComment: vi.fn(),
  deleteComment: vi.fn(),
  updateComment: vi.fn(),
  setCommentReaction: vi.fn(),
  removeCommentReaction: vi.fn(),
}))

vi.mock('../../../features/post/postApi', () => ({
  getPost: api.getPost,
}))

vi.mock('../../../features/comment/commentApi', () => ({
  getPostComments: api.getPostComments,
  getCommentReplies: api.getCommentReplies,
  createPostComment: api.createPostComment,
  deleteComment: api.deleteComment,
  updateComment: api.updateComment,
  setCommentReaction: api.setCommentReaction,
  removeCommentReaction: api.removeCommentReaction,
}))

vi.mock('../../../stores/authStore', () => ({
  useAuthStore: () => ({ profile: { id: 5 }, status: 'authenticated' }),
}))

const CommentSectionStub = {
  name: 'CommentSection',
  props: ['comments', 'currentUserId', 'nextCursor', 'loading', 'loadingMore', 'error', 'submitting', 'draft'],
  emits: ['create', 'reply', 'edit', 'delete', 'react', 'load-more', 'load-more-replies', 'update:draft'],
  template: '<section class="comment-section-stub"></section>',
}

async function mountPage() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/community/:name', component: { template: '<div />' } },
      { path: '/community/:name/posts/:postId', component: { template: '<div />' } },
    ],
  })
  await router.push('/community/algo/posts/10')
  await router.isReady()

  const wrapper = mount(PostDetailPage, {
    global: {
      plugins: [router],
      stubs: {
        UserNavbar: true,
        PostCard: true,
        CommentSection: CommentSectionStub,
      },
    },
  })
  await flushPromises()
  return { wrapper, router }
}

// Kiểm tra trang chi tiết tải đồng thời bài/comment, reload khi đổi route
// và truyền đúng cursor để load thêm reply thay vì dùng id của phần tử cuối.
describe('PostDetailPage comments', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    api.getPost.mockResolvedValue({
      id: 10,
      title: 'Post',
      content: 'Body',
      communityName: 'algo',
      commentCount: 0,
    })
    api.getPostComments.mockResolvedValue({ items: [], nextCursor: null })
    api.getCommentReplies.mockResolvedValue({ items: [], nextCursor: null, totalCount: 0 })
  })

  it('loads comments on first open, not only the post', async () => {
    const { wrapper } = await mountPage()

    expect(api.getPost).toHaveBeenCalledWith(10)
    expect(api.getPostComments).toHaveBeenCalledWith(10, { limit: 4 })
    expect(wrapper.findComponent(CommentSectionStub).exists()).toBe(true)
  })

  it('reloads both post and comments when the route post changes', async () => {
    const { router } = await mountPage()

    api.getPost.mockResolvedValue({ id: 11, title: 'Next post', communityName: 'algo', commentCount: 0 })
    await router.push('/community/algo/posts/11')
    await flushPromises()

    expect(api.getPost).toHaveBeenLastCalledWith(11)
    expect(api.getPostComments).toHaveBeenLastCalledWith(11, { limit: 4 })
  })

  it('uses nextRepliesCursor for Show more instead of the last reply id', async () => {
    api.getPostComments.mockResolvedValue({
      items: [
        {
          id: 1,
          content: 'Root comment',
          author: { userId: 7, name: 'B' },
          createdAt: '2026-01-01T00:00:00Z',
          directReplyCount: 7,
          nextRepliesCursor: 4,
          repliesLoaded: true,
          replies: [
            {
              id: 7,
              content: 'New reply',
              author: { userId: 5, name: 'A' },
              createdAt: '2026-01-01T00:00:00Z',
            },
          ],
        },
      ],
      nextCursor: null,
    })

    const { wrapper } = await mountPage()
    wrapper.findComponent(CommentSectionStub).vm.$emit('load-more-replies', { commentId: 1 })
    await flushPromises()

    expect(api.getCommentReplies).toHaveBeenCalledWith(1, { after: 4, limit: 4 })
  })
})
