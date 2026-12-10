import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { formatFullDate, formatRelativeTime } from '../useRelativeTime'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('useRelativeTime', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-11-27T12:00:00Z'))
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('định dạng các mốc thời gian tương đối và chuỗi không hợp lệ', () => {
    expect(formatRelativeTime('not-a-date')).toBe('')
    expect(formatRelativeTime('2026-11-27T11:59:30Z')).toBe('now')
    expect(formatRelativeTime('2026-11-27T11:45:00Z')).toBe('15m')
    expect(formatRelativeTime('2026-11-27T09:00:00Z')).toBe('3h')
    expect(formatRelativeTime('2026-11-25T12:00:00Z')).toBe('2d')
    expect(formatRelativeTime('2026-11-10T12:00:00Z')).toBe('2w')
    expect(formatRelativeTime('2026-09-01T12:00:00Z')).toContain('2026')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('định dạng ngày giờ đầy đủ và trả rỗng khi không hợp lệ', () => {
    expect(formatFullDate('invalid')).toBe('')
    expect(formatFullDate('2026-11-27T12:00:00Z')).toContain('2026')
  })
})
