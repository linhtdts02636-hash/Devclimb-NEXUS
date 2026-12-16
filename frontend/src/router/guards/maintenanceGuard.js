import { maintenanceApi } from '../../features/admin/maintenanceApi'
import { useAuthStore } from '../../stores/authStore'

const MAINTENANCE_PATH = '/maintenance'
// /login phải mở được để admin còn đăng nhập mà tắt bảo trì.
const ALWAYS_OPEN_PATHS = [MAINTENANCE_PATH, '/login']
const CACHE_MILLISECONDS = 10000

let cachedEnabled = false
let cachedAt = 0
let pendingCheck = null

// Trang bảo trì tự quay về / khi hết bảo trì; ghi lại kết quả để guard không đẩy ngược về trang bảo trì bằng cache cũ.
export function rememberMaintenanceStatus(enabled) {
  cachedEnabled = enabled
  cachedAt = Date.now()
}

export function forgetMaintenanceStatus() {
  cachedAt = 0
  pendingCheck = null
}

async function isMaintenanceEnabled() {
  if (Date.now() - cachedAt < CACHE_MILLISECONDS) return cachedEnabled
  // Nhiều lần điều hướng liên tiếp (chuyển hướng lồng nhau) dùng chung một request.
  pendingCheck ??= maintenanceApi
    .get()
    .then((enabled) => {
      rememberMaintenanceStatus(enabled)
      return enabled
    })
    // Không hỏi được thì cho qua: lỗi mạng không được tự khóa cả hệ thống.
    .catch(() => false)
    .finally(() => {
      pendingCheck = null
    })
  return pendingCheck
}

// Chặn ngay từ lúc mở trang, kể cả khách chưa đăng nhập; chỉ admin đã đăng nhập mới đi tiếp.
export async function checkMaintenanceAccess(destination) {
  if (ALWAYS_OPEN_PATHS.includes(destination.path)) return true
  if (!(await isMaintenanceEnabled())) return true

  // Chỉ chờ phiên đăng nhập khi đang bảo trì để đường bình thường không bị chậm thêm.
  const authStore = useAuthStore()
  await authStore.initialize()
  const isAdmin = authStore.status === 'authenticated' && authStore.profile?.admin === true
  return isAdmin ? true : MAINTENANCE_PATH
}
