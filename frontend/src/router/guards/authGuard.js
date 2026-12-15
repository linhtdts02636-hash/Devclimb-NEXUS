import { useAuthStore } from '../../stores/authStore'

// meta.guestOnly: người đã đăng nhập không cần xem /login. meta.requiresAuth: khách phải đăng nhập trước.
// meta.requiresAdmin: chỉ PLATFORM_ADMIN được vào; mọi trường hợp khác đều về trang chủ.
// meta.allowBanned: trang mà phiên bị khóa vẫn được vào (chỉ trang kháng cáo); các trang cần đăng nhập khác chuyển về đó.
export async function checkRouteAccess(destination) {
  const { guestOnly, requiresAuth, requiresAdmin, allowBanned } = destination.meta
  if (!guestOnly && !requiresAuth && !requiresAdmin) return true

  const authStore = useAuthStore()
  await authStore.initialize()
  if (authStore.status === 'banned') return allowBanned ? true : '/appeal'
  const isAuthenticated = authStore.status === 'authenticated'

  // Backend vẫn kiểm tra lại quyền admin và trả 403; guard này chỉ chặn điều hướng ở UI.
  if (requiresAdmin) {
    return isAuthenticated && authStore.profile?.admin === true ? true : '/'
  }
  if (guestOnly) return isAuthenticated ? '/' : true
  return isAuthenticated ? true : '/login'
}
