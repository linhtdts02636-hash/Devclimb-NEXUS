import { apiClient } from '../../config/apiClient'

// Gọi endpoint admin; axios tự gắn Bearer token qua interceptor trong apiClient.
export async function fetchAdminStatistics({ from, to } = {}) {
  // Chỉ gửi tham số thực sự có để backend tự áp range mặc định khi không truyền ngày.
  const params = {}
  if (from) params.from = from
  if (to) params.to = to

  const response = await apiClient.get('/admin/statistics', { params })
  return response.data
}
