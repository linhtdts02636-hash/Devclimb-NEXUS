// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createPinia } from 'pinia'
import PuzzleDiscussion from '../PuzzleDiscussion.vue'
import { getPuzzlePosts } from '../../postApi'

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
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

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('PuzzleDiscussion', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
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
