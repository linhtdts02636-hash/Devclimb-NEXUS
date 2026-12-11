import { describe, expect, it } from 'vitest'
import { describeApiError } from '../apiClient'

describe('describeApiError', () => {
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
