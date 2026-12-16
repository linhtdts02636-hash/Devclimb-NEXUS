import { apiClient } from '../../config/apiClient'

// targetType khớp ReportTargetType ở backend; type khớp ViolationType (xem VIOLATION_TYPES trong adminModerationApi).
export async function createReport({ targetType, targetId, type, description }) {
  await apiClient.post('/reports', { targetType, targetId, type, description: description || null })
}
