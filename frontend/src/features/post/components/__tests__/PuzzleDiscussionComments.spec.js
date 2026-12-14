// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import PuzzleDiscussion from '../PuzzleDiscussion.vue'
import { getPuzzlePosts } from '../../postApi'

const push = vi.fn()

vi.mock('vue-router', () => ({
  useRouter: () => ({ push }),
  RouterLink: { template: '<a><slot /></a>' },
}))

vi.mock('../../postApi', () => ({
  getPuzzlePosts: vi.fn(),
  deletePost: vi.fn(),
  createPuzzlePost: vi.fn(),
  updatePost: vi.fn(),
}))

globalThis.IntersectionObserver = class {
  observe() {}
  disconnect() {}
}

const discussionPost = {
  id: 77,
  author: { userId: 2, name: 'Bob' },
  title: 'How did you solve it?',
  content: 'Share your approach',
  createdAt: '2026-01-01T00:00:00Z',
  reaction: { upvotes: 0, downvotes: 0, myReaction: null },
  commentCount: 3,
}

describe('PuzzleDiscussion comments', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('opens the discussion detail route when the Comments button is clicked', async () => {
    getPuzzlePosts.mockResolvedValue({ posts: [discussionPost], nextCursor: null })
    const wrapper = mount(PuzzleDiscussion, {
      props: { puzzleId: 5, currentUserId: 1, solved: true },
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    await wrapper.find('.post__comment-btn').trigger('click')

    expect(push).toHaveBeenCalledWith('/puzzles/5/discussions/77')
  })
})
