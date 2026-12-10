import { describe, expect, it } from 'vitest'
import {
  formatContestCountdown,
  toContestCard,
  toContestDetail,
  toContestPuzzleCard,
} from '../contestMapper'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('contestMapper', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('định dạng đồng hồ đếm ngược cho UPCOMING, OPEN và CLOSED', () => {
    const base = Date.UTC(2026, 10, 27, 12, 0, 0)
    expect(formatContestCountdown(null, base)).toBe('')
    expect(formatContestCountdown({ status: 'CLOSED' }, base)).toBe('')

    expect(
      formatContestCountdown(
        {
          status: 'UPCOMING',
          startTime: new Date(base + 3661 * 1000).toISOString(),
          endTime: new Date(base + 7200 * 1000).toISOString(),
        },
        base,
      ),
    ).toBe('01:01:01')

    expect(
      formatContestCountdown(
        {
          status: 'OPEN',
          startTime: new Date(base - 60 * 1000).toISOString(),
          endTime: new Date(base + 90061 * 1000).toISOString(),
        },
        base,
      ),
    ).toBe('01d 01:01:01 REMAINING')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('chuyển đổi ContestDTO và ContestPuzzleDTO sang model card & chi tiết', () => {
    const card = toContestCard({
      id: 5,
      title: 'Winter Cup',
      status: 'CLOSED',
      communityId: 2,
      registeredCount: 15,
      puzzleCount: 4,
    })
    expect(card.actionLabel).toBe('View Standings')
    expect(card.community.name).toBe('Community #2')

    const detail = toContestDetail({
      id: 5,
      title: 'Winter Cup',
      status: 'OPEN',
      content: 'Rules',
      puzzleCount: 4,
      registeredCount: 15,
    })
    expect(detail.maxScore).toBe('400 Max Score')
    expect(detail.description).toBe('Rules')

    const easy = toContestPuzzleCard({ id: 1, points: 100, solved: true })
    const hard = toContestPuzzleCard({ id: 2, points: 500, solved: false })
    expect(easy.scoreTone).toBe('easy')
    expect(easy.solveLabel).toBe('Solved')
    expect(hard.scoreTone).toBe('hard')
    expect(hard.solveLabel).toBe('Solve')
  })
})
