import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { formatFullDate, formatRelativeTime } from '../useRelativeTime'

describe('useRelativeTime', () => {
  beforeEach(() => {
    vi.useFakeTimers()
    vi.setSystemTime(new Date('2026-11-27T12:00:00Z'))
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it('định dạng các mốc thời gian tương đối và chuỗi không hợp lệ', () => {
    expect(formatRelativeTime('not-a-date')).toBe('')
    expect(formatRelativeTime('2026-11-27T11:59:30Z')).toBe('now')
    expect(formatRelativeTime('2026-11-27T11:45:00Z')).toBe('15m')
    expect(formatRelativeTime('2026-11-27T09:00:00Z')).toBe('3h')
    expect(formatRelativeTime('2026-11-25T12:00:00Z')).toBe('2d')
    expect(formatRelativeTime('2026-11-10T12:00:00Z')).toBe('2w')
    expect(formatRelativeTime('2026-09-01T12:00:00Z')).toContain('2026')
  })

  it('định dạng ngày giờ đầy đủ và trả rỗng khi không hợp lệ', () => {
    expect(formatFullDate('invalid')).toBe('')
    expect(formatFullDate('2026-11-27T12:00:00Z')).toContain('2026')
  })
})
