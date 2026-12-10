import { describe, expect, it } from 'vitest'
import {
  defaultStatisticsRange,
  formatShortStatisticsDate,
  formatStatisticsDate,
  isValidIsoDate,
  statisticsRangeDays,
  subtractDays,
  todayInStatisticsTimeZone,
  validateStatisticsRange,
} from '../adminStatisticsDates'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('admin statistics date helpers', () => {
  // Range mặc định phải tính theo giờ Việt Nam, không phụ thuộc múi giờ máy chạy test.
  it('computes the default thirty-day range in Vietnam time', () => {
    const now = new Date('2026-12-02T18:30:00.000Z')
    expect(todayInStatisticsTimeZone(now)).toBe('2026-12-03')
    expect(defaultStatisticsRange(now)).toEqual({ from: '2026-11-04', to: '2026-12-03' })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('subtracts days across month boundaries', () => {
    expect(subtractDays('2026-03-02', 1)).toBe('2026-03-01')
    expect(subtractDays('2026-01-01', 1)).toBe('2025-12-31')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('rejects impossible dates such as 31 February', () => {
    expect(isValidIsoDate('2026-02-31')).toBe(false)
    expect(isValidIsoDate('2026-02-28')).toBe(true)
    expect(isValidIsoDate('03/12/2026')).toBe(false)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('validates complete, ordered and well-formed ranges', () => {
    expect(validateStatisticsRange({ from: '', to: '' })).toBe('')
    expect(validateStatisticsRange({ from: '2026-12-01', to: '' })).toMatch(/both/)
    expect(validateStatisticsRange({ from: '2026-13-01', to: '2026-12-02' })).toMatch(/yyyy-MM-dd/)
    expect(validateStatisticsRange({ from: '2026-12-03', to: '2026-12-02' })).toMatch(/on or before/)
    expect(validateStatisticsRange({ from: '2026-11-03', to: '2026-12-02' })).toBe('')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('rejects an end date in the future with its own message', () => {
    expect(validateStatisticsRange({ from: '2026-12-01', to: '2999-01-01' })).toMatch(/future/)
    expect(validateStatisticsRange({ from: '2999-01-02', to: '2999-01-01' })).toMatch(/on or before/)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('formats ISO dates without shifting the day across time zones', () => {
    expect(formatStatisticsDate('2026-12-02')).toBe('Dec 02, 2026')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('formats short chart labels without the year', () => {
    expect(formatShortStatisticsDate('2026-12-02')).toBe('Dec 2')
    expect(formatShortStatisticsDate('not-a-date')).toBe('not-a-date')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('counts inclusive range days for the previous-period label', () => {
    expect(statisticsRangeDays({ from: '2026-11-03', to: '2026-12-02' })).toBe(30)
    expect(statisticsRangeDays({ from: '2026-12-02', to: '2026-12-02' })).toBe(1)
    expect(statisticsRangeDays({ from: '2026-12-03', to: '2026-12-02' })).toBe(0)
    expect(statisticsRangeDays({ from: '', to: '' })).toBe(0)
  })
})
