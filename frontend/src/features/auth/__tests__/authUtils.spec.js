import { describe, expect, it } from 'vitest'
import { describeAuthError } from '../authErrors'
import {
  validateDisplayName,
  validateEmail,
  validateExistingPassword,
  validateNewPassword,
  validatePasswordConfirmation,
} from '../validation'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('validation', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('kiểm tra email hợp lệ, rỗng, sai định dạng và quá dài', () => {
    expect(validateEmail('   ')).toBe('Enter your email address.')
    expect(validateEmail('invalid-email')).toContain('@')
    expect(validateEmail(`${'a'.repeat(45)}@example.com`)).toContain('50')
    expect(validateEmail('  climber@example.com ')).toBe('')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('kiểm tra tên hiển thị và mật khẩu', () => {
    expect(validateDisplayName('  ')).toBe('Enter a display name.')
    expect(validateDisplayName('a'.repeat(51))).toContain('50')
    expect(validateDisplayName('Climber')).toBe('')

    expect(validateExistingPassword('')).toBe('Enter your password.')
    expect(validateExistingPassword('secret')).toBe('')

    expect(validateNewPassword('')).toBe('Enter a password.')
    expect(validateNewPassword('1234567')).toContain('8')
    expect(validateNewPassword('12345678')).toBe('')

    expect(validatePasswordConfirmation('12345678', '')).toBe('Enter your password again.')
    expect(validatePasswordConfirmation('12345678', '87654321')).toBe('Passwords do not match.')
    expect(validatePasswordConfirmation('12345678', '12345678')).toBe('')
  })
})

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('describeAuthError', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('ưu tiên thông báo từ backend trước mã lỗi Firebase', () => {
    expect(describeAuthError({ response: { data: { message: 'Account disabled.' } }, code: 'auth/user-disabled' })).toEqual({
      target: 'form',
      message: 'Account disabled.',
    })
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('bỏ qua các lỗi người dùng tự đóng popup', () => {
    expect(describeAuthError({ code: 'auth/popup-closed-by-user' })).toBeNull()
    expect(describeAuthError({ code: 'auth/cancelled-popup-request' })).toBeNull()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('ánh xạ lỗi theo trường nhập hoặc lỗi form và fallback mặc định', () => {
    expect(describeAuthError({ code: 'auth/email-already-in-use' }).target).toBe('email')
    expect(describeAuthError({ code: 'auth/weak-password' }).target).toBe('password')
    expect(describeAuthError({ code: 'auth/wrong-password' })).toEqual({
      target: 'form',
      message: 'Email or password is incorrect. Check both and try again, or reset your password.',
    })
    expect(describeAuthError({ code: 'unknown' })).toEqual({
      target: 'form',
      message: 'Something went wrong. Try again in a moment.',
    })
  })
})
