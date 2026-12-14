// Hỗ trợ nhận diện #tag đang gõ ngay trước con trỏ trong trình soạn thảo.
const ACTIVE_HASHTAG_RE = /(?:^|\s)#([a-zA-Z0-9_-]{0,50})$/

/**
 * Tìm #tag đang gõ tại vị trí con trỏ; trả về { query, start, end } hoặc null.
 */
export function findActiveHashtag(text, caret) {
  if (typeof text !== 'string' || typeof caret !== 'number' || caret < 0) return null
  const before = text.slice(0, caret)
  const match = ACTIVE_HASHTAG_RE.exec(before)
  if (!match) return null
  const query = match[1]
  const start = caret - query.length - 1
  return { query, start, end: caret }
}
