import { apiClient } from '../../config/apiClient'

// status nhận ALL, PENDING, RESOLVED hoặc DISMISSED; targetType nhận ALL, POST, COMMUNITY hoặc USER.
export const adminReportApi = {
  async list({ status = 'PENDING', targetType = 'ALL', page = 0, size = 20 } = {}) {
    const response = await apiClient.get('/admin/reports', { params: { status, targetType, page, size } })
    return response.data
  },
  async pendingCount() {
    const response = await apiClient.get('/admin/reports/pending-count')
    return Number(response.data) || 0
  },
  async changeStatus(id, status) {
    await apiClient.patch(`/admin/reports/${id}/status`, { status })
  },
}
