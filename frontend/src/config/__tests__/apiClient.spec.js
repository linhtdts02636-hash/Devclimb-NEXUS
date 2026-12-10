import { describe, expect, it } from 'vitest'
import { describeApiError } from '../apiClient'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('describeApiError', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('trả về code và message từ phản hồi backend', () => {
    expect(
      describeApiError({
        response: { data: { code: 'USER_BANNED', message: 'You are banned from this community.' } },
      }),
    ).toEqual({
      code: 'USER_BANNED',
      message: 'You are banned from this community.',
    })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('phân biệt lỗi mạng và lỗi chung không có response', () => {
    expect(describeApiError({ code: 'ERR_NETWORK' })).toEqual({
      code: undefined,
      message: 'Could not reach the server. Check your connection and try again.',
    })
    expect(describeApiError(new Error('unexpected'))).toEqual({
      code: undefined,
      message: 'Something went wrong. Try again in a moment.',
    })
  })
})
