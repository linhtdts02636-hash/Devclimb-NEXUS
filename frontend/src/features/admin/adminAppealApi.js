import { apiClient } from '../../config/apiClient'

export const adminAppealApi = {
  async list({ status = 'PENDING', page = 0, size = 20 } = {}) {
    const response = await apiClient.get('/admin/appeals', { params: { status, page, size } })
    return response.data
  },
  async pendingCount() {
    const response = await apiClient.get('/admin/appeals/pending-count')
    return response.data
  },
  // status: 'APPROVED' hoặc 'REJECTED'.
  async changeStatus(appealId, status) {
    await apiClient.patch(`/admin/appeals/${appealId}/status`, { status })
  },
}
