// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import PuzzleDiscussion from '../PuzzleDiscussion.vue'
import { getPuzzlePosts } from '../../postApi'

vi.mock('../../postApi', () => ({
  getPuzzlePosts: vi.fn(),
  deletePost: vi.fn(),
  createPuzzlePost: vi.fn(),
  updatePost: vi.fn(),
}))

class MockIntersectionObserver {
  observe() {}
  disconnect() {}
}
globalThis.IntersectionObserver = MockIntersectionObserver

describe('PuzzleDiscussion', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('shows locked state and hides Create post when backend returns PUZZLE_DISCUSSION_LOCKED', async () => {
    getPuzzlePosts.mockRejectedValue({
      response: {
        data: {
          code: 'PUZZLE_DISCUSSION_LOCKED',
          message: 'Pass every test to join the discussion.',
        },
      },
    })

    const wrapper = mount(PuzzleDiscussion, {
      props: {
        puzzleId: 5,
        currentUserId: 1,
        solved: false,
      },
      global: { plugins: [createPinia()] },
    })
    await flushPromises()

    expect(wrapper.find('.discussion-locked').exists()).toBe(true)
    expect(wrapper.text()).toContain('Pass every test to join the discussion.')
    expect(wrapper.find('.create-post-btn').exists()).toBe(false)

    // Khi người dùng nộp bài ACCEPTED (solved -> true), thảo luận tự động mở khoá.
    getPuzzlePosts.mockResolvedValue({ posts: [], nextCursor: null })
    await wrapper.setProps({ solved: true })
    await flushPromises()

    expect(getPuzzlePosts).toHaveBeenCalledTimes(2)
    expect(wrapper.find('.discussion-locked').exists()).toBe(false)
    expect(wrapper.find('.create-post-btn').exists()).toBe(true)
  })
})
