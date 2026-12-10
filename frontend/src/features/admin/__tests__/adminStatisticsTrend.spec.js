import { describe, expect, it } from 'vitest'
import {
  buildSparklinePath,
  formatChangeRate,
  trendCounts,
  trendTotal,
} from '../adminStatisticsTrend'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('admin statistics trend helpers', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('sums daily points and tolerates missing counts', () => {
    const points = [
      { date: '2026-11-01', count: 2 },
      { date: '2026-11-02', count: 0 },
      { date: '2026-11-03', count: 3 },
    ]

    expect(trendCounts(points)).toEqual([2, 0, 3])
    expect(trendTotal(points)).toBe(5)
    expect(trendTotal([])).toBe(0)
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('formats positive, negative and unchanged deltas', () => {
    expect(formatChangeRate(2, 3)).toMatchObject({ label: '+200%', tone: 'up' })
    expect(formatChangeRate(-0.25, 3)).toMatchObject({ label: '-25%', tone: 'down' })
    expect(formatChangeRate(0, 3)).toMatchObject({ label: '0%', tone: 'flat' })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('uses New or a dash when the previous period has no data', () => {
    expect(formatChangeRate(null, 3)).toMatchObject({ label: 'New', tone: 'flat' })
    expect(formatChangeRate(null, 0)).toMatchObject({ label: '—', tone: 'flat' })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('builds a flat sparkline for empty or all-zero data', () => {
    expect(buildSparklinePath([])).toBe('M0 26 L100 26')
    expect(buildSparklinePath([0, 0, 0])).toBe('M0.0 26.0 L50.0 26.0 L100.0 26.0')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('scales the sparkline between the minimum and maximum point', () => {
    const path = buildSparklinePath([1, 3, 2])

    expect(path.startsWith('M0.0 26.0')).toBe(true)
    expect(path).toContain('L50.0 2.0')
    expect(path).toContain('L100.0 14.0')
  })
})
