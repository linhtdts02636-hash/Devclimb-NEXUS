import { apiClient } from '../../config/apiClient'

// Giá trị phải khớp ViolationType ở backend (enum violation_type_enum trong PostgreSQL).
export const VIOLATION_TYPES = [
  { value: 'SPAM', label: 'Spam' },
  { value: 'HARASSMENT_OR_BULLYING', label: 'Harassment or bullying' },
  { value: 'HATE_SPEECH_OR_DISCRIMINATION', label: 'Hate speech or discrimination' },
  { value: 'THREATS_OR_VIOLENCE', label: 'Threats or violence' },
  { value: 'INAPPROPRIATE_CONTENT', label: 'Inappropriate content' },
  { value: 'FRAUD_OR_PHISHING', label: 'Fraud or phishing' },
  { value: 'MALICIOUS_OR_HARMFUL_CONTENT', label: 'Malicious or harmful content' },
  { value: 'OTHER_VIOLATIONS', label: 'Other violations' },
]

// Hai đối tượng (users, communities) dùng chung hình dạng endpoint nên gom về một factory.
function createModerationApi(resource) {
  const base = `/admin/${resource}`

  return {
    async list({ query = '', status = 'all', page = 0, size = 20 } = {}) {
      const response = await apiClient.get(base, { params: { query, status, page, size } })
      return response.data
    },
    async warnings(id) {
      const response = await apiClient.get(`${base}/${id}/warnings`)
      return response.data
    },
    async warn(id, { type, content, durationDays }) {
      const response = await apiClient.post(`${base}/${id}/warnings`, { type, content, durationDays })
      return response.data
    },
    async ban(id, { type, reason }) {
      await apiClient.post(`${base}/${id}/ban`, { type, reason })
    },
    async unban(id) {
      await apiClient.delete(`${base}/${id}/ban`)
    },
  }
}

export const adminUsersApi = createModerationApi('users')

export const adminCommunitiesApi = {
  ...createModerationApi('communities'),
  // Xoá cộng đồng bắt buộc gõ lại đúng tên để xác nhận, giống luồng xoá của chủ cộng đồng.
  async remove(id, confirmName) {
    await apiClient.delete(`/admin/communities/${id}`, { data: { confirmName } })
  },
}
