import { apiClient } from '../../config/apiClient'

// GET công khai (kể cả chưa đăng nhập); PUT chỉ admin.
export const maintenanceApi = {
  async get() {
    const response = await apiClient.get('/maintenance')
    return Boolean(response.data?.enabled)
  },
  async set(enabled) {
    const response = await apiClient.put('/admin/maintenance', { enabled })
    return Boolean(response.data?.enabled)
  },
}
