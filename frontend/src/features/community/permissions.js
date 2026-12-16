// Id trùng với tên enum CommunityPermission ở backend, nơi là nguồn dữ liệu chuẩn.
export const PERMISSIONS = [
  { id: 'PIN_POSTS', label: 'Pin posts', hint: 'Pin and unpin posts at the top of the community.' },
  { id: 'REMOVE_CONTENT', label: 'Remove posts and comments', hint: 'Take down content that breaks the rules.' },
  { id: 'CREATE_PUZZLES', label: 'Create puzzles', hint: 'Add problems to the community library.' },
  { id: 'RUN_CONTESTS', label: 'Run contests', hint: 'Create and edit contests.' },
  { id: 'MANAGE_MEMBERS', label: 'Manage members', hint: 'Assign roles and remove members.' },
  { id: 'ATTACH_FILES', label: 'Attach files', hint: 'Attach non-image files to posts. Anyone can attach images.' },
  { id: 'WARN_MEMBERS', label: 'Warn members', hint: 'Warn members; too many warnings ban them.' },
  { id: 'BAN_MEMBERS', label: 'Ban members', hint: 'Ban and unban members.' },
  { id: 'COMMENT', label: 'Comment', hint: 'Comment on posts.', comingSoon: true },
]

// Quyền được đặt cho vai trò mặc định (áp cho mọi thành viên). Quyền điều hành bị loại; backend kiểm tra lại
// (CommunityPermission.ALLOWED_FOR_DEFAULT_ROLE) nên đây chỉ là danh sách để hiển thị.
export const DEFAULT_ROLE_PERMISSION_IDS = ['CREATE_PUZZLES', 'RUN_CONTESTS', 'ATTACH_FILES', 'COMMENT']

export function describePermission(permissionId) {
  return PERMISSIONS.find((permission) => permission.id === permissionId)?.label ?? permissionId
}
