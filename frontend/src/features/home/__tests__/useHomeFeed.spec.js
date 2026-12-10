// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useHomeFeed } from '../useHomeFeed'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('useHomeFeed', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    localStorage.clear()
    vi.useFakeTimers()
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('khởi tạo mặc định ở chế độ new user và lọc theo cold-start rank', () => {
    const feed = useHomeFeed()
    expect(feed.mode.value).toBe('new')
    expect(feed.isOnboardingActive.value).toBe(true)
    expect(feed.visibleItems.value.map((i) => i.id)).toEqual(['p4', 'p5', 's4', 'c1'])
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('chuyển sang chế độ returning, lọc tab và tải thêm mục feed', () => {
    const feed = useHomeFeed({ initialMode: 'returning' })
    expect(feed.mode.value).toBe('returning')
    expect(feed.isOnboardingActive.value).toBe(false)
    expect(feed.visibleItems.value).toHaveLength(6)
    expect(feed.hasMoreItems.value).toBe(true)

    feed.loadMore()
    expect(feed.isLoadingMore.value).toBe(true)
    vi.advanceTimersByTime(450)
    expect(feed.isLoadingMore.value).toBe(false)
    expect(feed.visibleItems.value.length).toBeGreaterThan(6)

    feed.setFilter('puzzle')
    expect(feed.visibleItems.value.every((item) => item.type === 'puzzle')).toBe(true)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('hỗ trợ ẩn thẻ kèm hoàn tác (Undo), lưu, thích, đăng ký và Why this?', () => {
    const onNotify = vi.fn()
    const feed = useHomeFeed({ initialMode: 'returning', onNotify })

    feed.toggleWhy('p1')
    expect(feed.whyOpen.p1).toBe(true)

    feed.toggleSave('p1')
    expect(feed.savedItems.p1).toBe(true)
    expect(onNotify).toHaveBeenCalledWith('Saved to your list.')

    feed.toggleLike('s1')
    expect(feed.likedItems.s1).toBe(true)

    feed.toggleRegister('c1')
    expect(feed.registeredContests.c1).toBe(true)

    feed.hideItem('p1')
    expect(feed.hiddenItems.p1).toBe(true)
    const undoCallback = onNotify.mock.calls.at(-1)[2]
    undoCallback()
    expect(feed.hiddenItems.p1).toBeUndefined()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('quản lý tiến trình onboarding và lưu vào localStorage', () => {
    const feed = useHomeFeed({ initialMode: 'new' })

    // Chưa chọn ngôn ngữ thì không qua bước 1 được.
    feed.completeOnboardingStep(1)
    expect(feed.onboarding.step).toBe(1)

    feed.toggleOnboardingLanguage('py')
    feed.setOnboardingLevel('some')
    feed.completeOnboardingStep(1)
    expect(feed.onboarding.d1).toBe(true)
    expect(feed.onboarding.step).toBe(2)

    feed.finishOnboardingLater()
    expect(feed.isOnboardingActive.value).toBe(false)
    expect(feed.showSetupBar.value).toBe(true)

    feed.resumeOnboarding()
    expect(feed.isOnboardingActive.value).toBe(true)
    expect(feed.onboarding.step).toBe(2)
  })
})
