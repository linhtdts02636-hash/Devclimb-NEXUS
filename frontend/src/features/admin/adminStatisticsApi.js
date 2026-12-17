import { apiClient } from '../../config/apiClient'

// Gọi endpoint admin; axios tự gắn Bearer token qua interceptor trong apiClient.
// Tổng nhẹ cho sidebar: nhanh hơn nhiều so với /admin/statistics vì không dựng biểu đồ theo ngày.
export async function fetchAdminOverviewTotals() {
  const response = await apiClient.get('/admin/stats/overview')
  return response.data
}

export async function fetchAdminStatistics({ from, to } = {}) {
  // Chỉ gửi tham số thực sự có để backend tự áp range 30 ngày mặc định khi không truyền ngày.
  // Backend luôn tính theo múi giờ Asia/Ho_Chi_Minh và không nhận khoảng ngày tương lai.
  const params = {}
  if (from) params.from = from
  if (to) params.to = to

  const response = await apiClient.get('/admin/statistics', { params })
  return response.data
}
