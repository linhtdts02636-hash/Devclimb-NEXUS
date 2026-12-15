// Bảng ánh xạ loại thông báo sang tab và biểu tượng. Tên loại là NotificationKind của backend.
const CATEGORY_OF_KIND = {
  MENTION: 'activity',
  MENTION_EVERYONE: 'activity',
  MENTION_ROLE: 'activity',
  COMMENT_REPLY: 'activity',
  COMMENT_MENTION: 'activity',
  FOLLOW: 'activity',
  POST_LIKES: 'activity',
  NEW_POST: 'content',
  NEW_PUZZLE: 'content',
  NEW_CONTEST: 'content',
  WARNED: 'moderation',
  BANNED: 'moderation',
  UNBANNED: 'moderation',
  CONTENT_REMOVED: 'moderation',
  PLATFORM_WARNED: 'moderation',
  PLATFORM_BANNED: 'moderation',
  COMMUNITY_FROZEN: 'moderation',
}

const ICON_PATHS = {
  mention: 'M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0zm0 0v1.5a2.5 2.5 0 0 0 5 0V12a9 9 0 1 0-3.5 7.1',
  reply: 'M9 17l-5-5 5-5M4 12h9a7 7 0 0 1 7 7',
  follow: 'M15 19v-1a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v1M8.5 10a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM19 8v6M22 11h-6',
  likes: 'M12 20s-7-4.4-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.6-7 10-7 10z',
  post: 'M5 4h14v16H5zM8 9h8M8 13h8M8 17h5',
  puzzle: 'M10 4h4v3a2 2 0 1 0 4 0h2v6h-3a2 2 0 1 0 0 4h3v3H4V4h6z',
  contest: 'M8 4h8v5a4 4 0 0 1-8 0V4zM6 5H4v2a3 3 0 0 0 3 3M18 5h2v2a3 3 0 0 1-3 3M12 13v4M8 20h8',
  warn: 'M12 3 2 20h20L12 3zM12 10v4M12 17v.5',
  ban: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM6 6l12 12',
  ok: 'm5 12 5 5 9-10',
}

const ICON_OF_KIND = {
  MENTION: 'mention',
  MENTION_EVERYONE: 'mention',
  MENTION_ROLE: 'mention',
  COMMENT_REPLY: 'reply',
  COMMENT_MENTION: 'mention',
  FOLLOW: 'follow',
  POST_LIKES: 'likes',
  NEW_POST: 'post',
  NEW_PUZZLE: 'puzzle',
  NEW_CONTEST: 'contest',
  WARNED: 'warn',
  CONTENT_REMOVED: 'warn',
  PLATFORM_WARNED: 'warn',
  BANNED: 'ban',
  PLATFORM_BANNED: 'ban',
  COMMUNITY_FROZEN: 'ban',
  UNBANNED: 'ok',
}

export const NOTIFICATION_TABS = [
  { value: '', label: 'All' },
  { value: 'activity', label: 'Activity' },
  { value: 'content', label: 'New content' },
  { value: 'moderation', label: 'Moderation' },
]

export function categoryOfKind(kind) {
  return CATEGORY_OF_KIND[kind] ?? 'activity'
}

export function iconPathOf(kind) {
  return ICON_PATHS[ICON_OF_KIND[kind] ?? 'post']
}

// Đường dẫn khi bấm vào thông báo; null nghĩa là thông báo không có đích (ví dụ bài đã bị gỡ).
export function destinationOf(notification) {
  const { postId, communityName, puzzleId, contestId, actorId, kind } = notification
  // Bình luận trong thảo luận puzzle dẫn tới trang thảo luận; người chưa giải puzzle sẽ thấy thông báo khóa thân thiện.
  if (postId && puzzleId) return `/puzzles/${puzzleId}/discussions/${postId}`
  if (postId && communityName) return `/community/${encodeURIComponent(communityName)}/posts/${postId}`
  if (puzzleId) return `/puzzle/${puzzleId}`
  if (contestId) return `/contest/${contestId}`
  if (kind === 'FOLLOW' && actorId) return `/user/${actorId}`
  if (communityName) return `/community/${encodeURIComponent(communityName)}`
  return null
}

const DAY_MILLISECONDS = 24 * 60 * 60 * 1000

function startOfDay(date) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime()
}

export function groupLabelOf(createdAt, now = new Date()) {
  const created = new Date(createdAt).getTime()
  const today = startOfDay(now)
  if (created >= today) return 'Today'
  if (created >= today - DAY_MILLISECONDS) return 'Yesterday'
  if (created >= today - 6 * DAY_MILLISECONDS) return 'This week'
  return 'Earlier'
}

// Danh sách đã sắp mới nhất trước, nên mỗi nhóm chỉ xuất hiện một lần liên tục.
export function groupNotifications(notifications, now = new Date()) {
  const groups = []
  for (const notification of notifications) {
    const label = groupLabelOf(notification.createdAt, now)
    const last = groups[groups.length - 1]
    if (last?.label === label) last.items.push(notification)
    else groups.push({ label, items: [notification] })
  }
  return groups
}
