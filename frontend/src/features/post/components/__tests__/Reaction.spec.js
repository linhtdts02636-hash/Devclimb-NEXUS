// @vitest-environment jsdom
import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import Reaction from '../Reaction.vue'
import { setPostReaction, removePostReaction } from '../../postApi'
import { describeApiError } from '../../../../config/apiClient'

// Mock module apiClient để kiểm soát thông báo lỗi API hiển thị trên component.
vi.mock('../../../../config/apiClient', () => ({
  describeApiError: vi.fn((error) => ({ message: error?.message ?? 'Lỗi không xác định' })),
}))

// Mock module postApi để kiểm soát lời gọi API set/remove reaction (không gọi thật).
vi.mock('../../postApi', () => ({
  setPostReaction: vi.fn(),
  removePostReaction: vi.fn(),
}))

// Lấy reference đến các mock function để thiết lập giá trị trả về / lỗi trong từng test.
const mockedSetPostReaction = vi.mocked(setPostReaction)
const mockedRemovePostReaction = vi.mocked(removePostReaction)

// Props mặc định cho component Reaction trong các test.
const props = {
  postId: 42,
  reaction: { upvotes: 3, downvotes: 1, myReaction: null },
}

// Helper mount component Reaction với props tùy chọn.
function mountReaction(overrides = {}) {
  return mount(Reaction, {
    props: { ...props, ...overrides },
    global: {
      stubs: {
        transition: false,
        'transition-group': false,
      },
    },
  })
}

// Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
beforeEach(() => {
  vi.clearAllMocks() // Xóa lần gọi mock giữa các test.
  vi.useFakeTimers() // Dùng bộ đếm thời gian giả để kiểm soát SEND_DELAY_MS (300ms).
  vi.mocked(describeApiError).mockReturnValue({ message: 'network error' })
})

afterEach(() => {
  vi.useRealTimers() // Trở lại bộ đếm thời gian thật sau mỗi test.
})

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('Reaction', () => {
  // Kiểm tra render ban đầu: số up/down, trạng thái active, không có lỗi.
  it('hiển thị số up/down và trạng thái active đúng', () => {
    const wrapper = mountReaction({
      reaction: { upvotes: 10, downvotes: 2, myReaction: 'LIKE' },
    })

    expect(wrapper.find('.reaction__button--up').classes()).toContain('is-active')
    expect(wrapper.find('.reaction__button--down').classes()).not.toContain('is-active')
    expect(wrapper.find('.reaction__count').text()).toBe('10')
    expect(wrapper.find('.reaction__error').exists()).toBe(false)
  })

  // Bấm upvote: sau SEND_DELAY_MS (300ms) thì mới gọi setPostReaction (debounce).
  it('bấm upvote thì gọi setPostReaction sau SEND_DELAY_MS', async () => {
    mockedSetPostReaction.mockResolvedValue({ upvotes: 4, downvotes: 1, myReaction: 'LIKE' })
    const wrapper = mountReaction()

    wrapper.find('.reaction__button--up').trigger('click')
    expect(mockedSetPostReaction).not.toHaveBeenCalled() // Chưa đến giờ gọi.

    vi.advanceTimersByTime(300) // Chạy nhanh tiến bộ 300ms để hẹn giờ gọi API.
    await flushPromises()
    expect(mockedSetPostReaction).toHaveBeenCalledWith(42, 'LIKE')
  })

  // Bấm lại nút đang chọn (upvote khi myReaction là LIKE) -> bỏ reaction -> gọi remove.
  it('bấm lại nút đang chọn thì bỏ reaction (gọi remove)', async () => {
    mockedSetPostReaction.mockResolvedValue({ upvotes: 3, downvotes: 1, myReaction: 'LIKE' })
    const wrapper = mountReaction({
      reaction: { upvotes: 3, downvotes: 1, myReaction: 'LIKE' },
    })

    wrapper.find('.reaction__button--up').trigger('click')
    vi.advanceTimersByTime(300)
    await flushPromises()
    expect(mockedRemovePostReaction).toHaveBeenCalledWith(42)
    expect(mockedSetPostReaction).not.toHaveBeenCalled()
  })

  // Bấm downvote khi chưa chọn -> gán DISLIKE và gọi setPostReaction.
  it('bấm downvote khi chưa chọn thì gán DISLIKE', async () => {
    mockedSetPostReaction.mockResolvedValue({ upvotes: 3, downvotes: 2, myReaction: 'DISLIKE' })
    const wrapper = mountReaction()

    wrapper.find('.reaction__button--down').trigger('click')
    vi.advanceTimersByTime(300)
    await flushPromises()
    expect(mockedSetPostReaction).toHaveBeenCalledWith(42, 'DISLIKE')
    expect(wrapper.find('.reaction__button--down').classes()).toContain('is-active')
  })

  // Lỗi API -> hiện thông báo lỗi và quay về trạng thái cũ.
  it('lỗi API thì hiện thông báo lỗi và quay về trạng thái cũ', async () => {
    mockedSetPostReaction.mockRejectedValue(new Error('network'))
    const wrapper = mountReaction({
      reaction: { upvotes: 3, downvotes: 1, myReaction: null },
    })

    wrapper.find('.reaction__button--up').trigger('click')
    vi.advanceTimersByTime(300)
    await flushPromises()

    expect(wrapper.find('.reaction__error').exists()).toBe(true)
    expect(wrapper.text()).toContain('Your reaction could not be saved')
  })

  // Nhiều lần bấm nhanh vẫn chỉ gửi một request (debounce ngăn request trùng/lậpulant).
  it('chỉ gửi một request cho nhiều lần bấm nhanh', async () => {
    mockedSetPostReaction.mockResolvedValue({ upvotes: 5, downvotes: 1, myReaction: 'LIKE' })
    const wrapper = mountReaction()

    wrapper.find('.reaction__button--up').trigger('click')
    wrapper.find('.reaction__button--up').trigger('click')
    wrapper.find('.reaction__button--up').trigger('click')

    vi.advanceTimersByTime(300)
    await flushPromises()
    expect(mockedSetPostReaction).toHaveBeenCalledTimes(1)
  })

  // Kiểm tra aria-label theo ngữ pháp số ít/nhiều (accessibility).
  it('aria-label hiển thị số phiếu đúng số ít/nhiều', () => {
    const wrapper = mountReaction({
      reaction: { upvotes: 1, downvotes: 0, myReaction: null },
    })

    expect(wrapper.find('.reaction__button--up').attributes('aria-label')).toBe('Upvote, 1 vote')
    expect(wrapper.find('.reaction__button--down').attributes('aria-label')).toBe('Downvote, 0 votes')
  })
})
