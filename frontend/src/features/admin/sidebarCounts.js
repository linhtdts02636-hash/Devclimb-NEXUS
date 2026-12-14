import { ref } from 'vue'
import { adminAppealApi } from './adminAppealApi'
import { adminReportApi } from './adminReportApi'
import { fetchAdminOverviewTotals } from './adminStatisticsApi'

// Giữ ở cấp module để chuyển giữa các trang admin vẫn thấy số lần trước trong lúc tải số mới.
const sharedCounts = ref({})
const pendingReports = ref(0)
const pendingAppeals = ref(0)

export function useSidebarCounts() {
  async function refreshCounts() {
    try {
      const totals = await fetchAdminOverviewTotals()
      sharedCounts.value = { users: totals.totalUsers ?? 0, communities: totals.totalCommunities ?? 0 }
    } catch {
      // Không lấy được thì giữ số cũ; lần đầu chưa có thì các mục hiện 0 như trước.
    }
  }

  async function refreshPendingReports() {
    try {
      pendingReports.value = await adminReportApi.pendingCount()
    } catch {
      // Không tải được thì ẩn huy hiệu, các phần khác vẫn dùng bình thường.
      pendingReports.value = 0
    }
  }

  async function refreshPendingAppeals() {
    try {
      pendingAppeals.value = await adminAppealApi.pendingCount()
    } catch {
      // Giống báo cáo: không tải được thì ẩn huy hiệu.
      pendingAppeals.value = 0
    }
  }

  return { sharedCounts, refreshCounts, pendingReports, refreshPendingReports, pendingAppeals, refreshPendingAppeals }
}
