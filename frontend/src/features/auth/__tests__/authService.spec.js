import { beforeEach, describe, expect, it, vi } from 'vitest'

const firebaseAuthMocks = vi.hoisted(() => ({
  auth: { currentUser: null },
  credentialFn: vi.fn((email, password) => ({ email, password })),
  reauthenticateWithCredential: vi.fn(),
  updatePassword: vi.fn(),
}))

vi.mock('firebase/auth', () => ({
  browserLocalPersistence: {},
  browserSessionPersistence: {},
  createUserWithEmailAndPassword: vi.fn(),
  EmailAuthProvider: { credential: firebaseAuthMocks.credentialFn },
  GithubAuthProvider: vi.fn(),
  GoogleAuthProvider: vi.fn(),
  reauthenticateWithCredential: firebaseAuthMocks.reauthenticateWithCredential,
  sendEmailVerification: vi.fn(),
  sendPasswordResetEmail: vi.fn(),
  setPersistence: vi.fn(),
  signInWithEmailAndPassword: vi.fn(),
  signInWithPopup: vi.fn(),
  signOut: vi.fn(),
  updatePassword: firebaseAuthMocks.updatePassword,
  updateProfile: vi.fn(),
}))

vi.mock('../../../config/firebase', () => ({
  auth: firebaseAuthMocks.auth,
}))

import { changePassword, hasPasswordProvider } from '../authService'

// Kiểm thử helper kiểm tra nhà cung cấp mật khẩu và đổi mật khẩu qua Firebase Auth.
describe('authService password helpers', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    firebaseAuthMocks.auth.currentUser = {
      email: 'linh@example.com',
      providerData: [{ providerId: 'password' }],
    }
    firebaseAuthMocks.reauthenticateWithCredential.mockResolvedValue()
    firebaseAuthMocks.updatePassword.mockResolvedValue()
  })

  it('xác định đúng tài khoản có đăng nhập bằng mật khẩu', () => {
    expect(hasPasswordProvider()).toBe(true)
    expect(hasPasswordProvider({ providerData: [{ providerId: 'google.com' }] })).toBe(false)
    expect(hasPasswordProvider(null)).toBe(false)
  })

  it('xác thực lại và cập nhật mật khẩu mới trên Firebase', async () => {
    await changePassword({ currentPassword: 'old-password', newPassword: 'new-password-123' })

    expect(firebaseAuthMocks.credentialFn).toHaveBeenCalledWith('linh@example.com', 'old-password')
    expect(firebaseAuthMocks.reauthenticateWithCredential).toHaveBeenCalledWith(
      firebaseAuthMocks.auth.currentUser,
      { email: 'linh@example.com', password: 'old-password' },
    )
    expect(firebaseAuthMocks.updatePassword).toHaveBeenCalledWith(
      firebaseAuthMocks.auth.currentUser,
      'new-password-123',
    )
  })

  it('báo lỗi nếu không có người dùng email đang đăng nhập', async () => {
    firebaseAuthMocks.auth.currentUser = null

    await expect(
      changePassword({ currentPassword: 'old-password', newPassword: 'new-password-123' }),
    ).rejects.toThrow('No authenticated email account found.')
    expect(firebaseAuthMocks.updatePassword).not.toHaveBeenCalled()
  })
})
