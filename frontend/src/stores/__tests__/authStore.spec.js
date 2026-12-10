// @vitest-environment jsdom
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'

const authMocks = vi.hoisted(() => ({
  auth: { currentUser: null },
  onAuthStateChanged: vi.fn(),
  createSession: vi.fn(),
  requiresEmailVerification: vi.fn(() => false),
  signOutCurrentUser: vi.fn(),
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('firebase/auth', () => ({
  onAuthStateChanged: authMocks.onAuthStateChanged,
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../config/firebase', () => ({
  auth: authMocks.auth,
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../features/auth/authApi', () => ({
  createSession: authMocks.createSession,
}))

// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../../features/auth/authService', () => ({
  requiresEmailVerification: authMocks.requiresEmailVerification,
  signOutCurrentUser: authMocks.signOutCurrentUser,
}))

import { useAuthStore } from '../authStore'
import { checkRouteAccess } from '../../router/guards/authGuard'
import { FAVORITE_COMMUNITIES_KEY, RECENT_COMMUNITIES_KEY } from '../../features/community/storageKeys'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('useAuthStore & authGuard', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    setActivePinia(createPinia())
    vi.clearAllMocks()
    authMocks.auth.currentUser = null
    authMocks.requiresEmailVerification.mockReturnValue(false)
    localStorage.clear()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('đặt trạng thái signedOut và xoá danh sách cộng đồng đã lưu khi chưa đăng nhập', async () => {
    localStorage.setItem(RECENT_COMMUNITIES_KEY, '["algo"]')
    localStorage.setItem(FAVORITE_COMMUNITIES_KEY, '["algo"]')

    const store = useAuthStore()
    await store.resolveSession()

    expect(store.status).toBe('signedOut')
    expect(store.profile).toBeNull()
    expect(localStorage.getItem(RECENT_COMMUNITIES_KEY)).toBeNull()
    expect(localStorage.getItem(FAVORITE_COMMUNITIES_KEY)).toBeNull()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('đặt needsEmailVerification khi tài khoản mật khẩu chưa xác minh email', async () => {
    authMocks.auth.currentUser = { email: 'new@example.com' }
    authMocks.requiresEmailVerification.mockReturnValue(true)

    const store = useAuthStore()
    await store.resolveSession()

    expect(store.status).toBe('needsEmailVerification')
    expect(store.pendingVerificationEmail).toBe('new@example.com')
    expect(authMocks.createSession).not.toHaveBeenCalled()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('đăng xuất Firebase nếu backend trả lỗi 4xx khi tạo phiên', async () => {
    authMocks.auth.currentUser = { email: 'banned@example.com' }
    authMocks.createSession.mockRejectedValue({ response: { status: 403 } })

    const store = useAuthStore()
    await expect(store.resolveSession()).rejects.toBeTruthy()

    expect(authMocks.signOutCurrentUser).toHaveBeenCalledTimes(1)
    expect(store.status).toBe('signedOut')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('checkRouteAccess điều hướng đúng theo requiresAuth và guestOnly', async () => {
    authMocks.auth.currentUser = { email: 'ok@example.com' }
    authMocks.createSession.mockResolvedValue({ id: 1, name: 'Climber' })
    authMocks.onAuthStateChanged.mockImplementation((_auth, callback) => callback(authMocks.auth.currentUser))

    expect(await checkRouteAccess({ meta: {} })).toBe(true)
    expect(await checkRouteAccess({ meta: { requiresAuth: true } })).toBe(true)
    expect(await checkRouteAccess({ meta: { guestOnly: true } })).toBe('/')

    const store = useAuthStore()
    await store.logout()
    expect(store.status).toBe('signedOut')
    expect(await checkRouteAccess({ meta: { requiresAuth: true } })).toBe('/login')
    expect(await checkRouteAccess({ meta: { guestOnly: true } })).toBe(true)
  })

  // Guest và user thường đều bị đưa về "/", chỉ profile có admin = true mới qua được.
  it('checkRouteAccess chỉ cho admin vào requiresAdmin và đưa mọi người khác về trang chủ', async () => {
    authMocks.auth.currentUser = { email: 'user@example.com' }
    authMocks.createSession.mockResolvedValue({ id: 9, name: 'Climber', admin: false })
    authMocks.onAuthStateChanged.mockImplementation((_auth, callback) => callback(authMocks.auth.currentUser))

    expect(await checkRouteAccess({ meta: { requiresAdmin: true } })).toBe('/')

    const store = useAuthStore()
    authMocks.createSession.mockResolvedValue({ id: 6, name: 'Admin', admin: true })
    await store.resolveSession()

    expect(await checkRouteAccess({ meta: { requiresAdmin: true } })).toBe(true)

    await store.logout()
    expect(await checkRouteAccess({ meta: { requiresAdmin: true } })).toBe('/')
  })
})
