// Dữ liệu mẫu cho trang cài đặt người dùng và lịch sử cảnh cáo (chỉ dùng ở frontend).

export const sampleUserSettingsProfile = {
  id: 904,
  handle: 'usr_904x',
  displayName: 'Alex Thorne',
  bio: 'Systems engineer focused on distributed consensus, low-latency C++ engines, and competitive graph algorithms.',
  email: 'alex.thorne@devclimb.io',
  emailVerified: true,
  avatarUrl: '',
  bannerUrl: '',
  contestStrikes: 1,
  lastCheckedAt: '2026-12-12 14:02 UTC',
}

// Danh sách cảnh cáo mẫu để hiển thị dạng bảng trong tab cảnh cáo / trạng thái tài khoản.
export const sampleUserWarns = [
  {
    id: 101,
    reason: 'Off-topic spam in puzzle discussion thread',
    source: 'c/algorithms',
    issuedBy: 'mod_linh',
    type: 'Community',
    issuedAt: '2026-11-28',
    expiresAt: '2026-12-28',
    status: 'ACTIVE',
  },
  {
    id: 94,
    reason: 'Multiple rapid duplicate submissions during rated round',
    source: 'Weekly Round 18',
    issuedBy: 'system_judge',
    type: 'Contest',
    issuedAt: '2026-10-15',
    expiresAt: '2026-11-15',
    status: 'EXPIRED',
  },
  {
    id: 72,
    reason: 'Unformatted spoiler code posted without collapsible block',
    source: 'c/dynamic-programming',
    issuedBy: 'mod_khang',
    type: 'Community',
    issuedAt: '2026-08-03',
    expiresAt: '2026-09-03',
    status: 'EXPIRED',
  },
]
