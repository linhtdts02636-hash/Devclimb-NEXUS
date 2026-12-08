// Dấu mention trong nội dung bài: @[Tên](u:ID) người dùng, @[Tên](r:ID) vai trò, @[everyone](e:0) mọi người.
const TOKEN_PATTERN = /@\[([^\]]{1,100})\]\((u|r|e):(\d+)\)/g
const MAXIMUM_SUGGESTIONS = 6

const KIND_OF_PREFIX = { u: 'user', r: 'role', e: 'everyone' }

export function formatMentionToken(candidate) {
  const prefix = candidate.kind === 'user' ? 'u' : candidate.kind === 'role' ? 'r' : 'e'
  // Tên có dấu ] hoặc xuống dòng sẽ phá cú pháp nên bị loại.
  const safeName = candidate.name.replace(/[\]\r\n]/g, '')
  return `@[${safeName}](${prefix}:${candidate.id})`
}

// Ô soạn bài hiển thị "@Tên" cho gọn; dấu đầy đủ chỉ tồn tại ở nội dung gửi lên server.
export function mentionDisplayOf(candidate) {
  return '@' + candidate.name.replace(/[\]\r\n]/g, '')
}

// Chuyển nội dung đã lưu sang dạng hiển thị trong ô soạn, kèm danh sách mention để chuyển ngược lại khi gửi.
export function tokensToDisplay(content) {
  const mentions = []
  const text = content.replace(TOKEN_PATTERN, (token, name) => {
    const display = '@' + name
    if (!mentions.some((mention) => mention.display === display && mention.token === token)) {
      mentions.push({ display, token })
    }
    return display
  })
  return { text, mentions }
}

// Dạng chữ thường "@Tên" của nội dung, dùng cho tiêu đề cắt ngắn và trích dẫn nơi không vẽ được chip.
export function mentionsToPlainText(content) {
  return content.replace(TOKEN_PATTERN, (token, name) => '@' + name)
}

function escapeForPattern(text) {
  return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
}

// Chuyển "@Tên" trong ô soạn về dấu đầy đủ. Chỉ thay khi "@Tên" đứng riêng (không dính chữ phía sau), tên dài thử trước,
// không phân biệt hoa thường. Cùng một tên hiển thị thì mục đứng sau trong danh sách thắng (mention đã chọn đứng cuối).
export function displayToTokens(text, mentions) {
  if (!mentions.length) return text
  const tokenByDisplay = new Map()
  for (const mention of mentions) tokenByDisplay.set(mention.display.toLowerCase(), mention.token)
  const alternatives = [...tokenByDisplay.keys()].sort((a, b) => b.length - a.length).map(escapeForPattern)
  const pattern = new RegExp(`(^|[^\\p{L}\\p{N}_@])(${alternatives.join('|')})(?![\\p{L}\\p{N}_])`, 'giu')
  return text.replace(pattern, (_whole, before, display) => before + tokenByDisplay.get(display.toLowerCase()))
}

// Mention có thể nhận ra từ chữ gõ tay: thành viên, và (nếu có quyền) @everyone cùng các vai trò.
// Tên trùng nhau (không phân biệt hoa thường) bị bỏ để không đoán nhầm người; muốn chọn thì dùng gợi ý.
export function buildAutoMentions({ members, roles, canMentionEveryone, currentUserId }) {
  const candidates = []
  if (canMentionEveryone) {
    candidates.push({ kind: 'everyone', id: 0, name: 'everyone' })
    for (const role of roles) candidates.push({ kind: 'role', id: role.id, name: role.name })
  }
  for (const member of members) {
    if (member.userId !== currentUserId) candidates.push({ kind: 'user', id: member.userId, name: member.name })
  }
  const countByName = new Map()
  for (const candidate of candidates) {
    const key = candidate.name.toLowerCase()
    countByName.set(key, (countByName.get(key) ?? 0) + 1)
  }
  return candidates
    .filter((candidate) => countByName.get(candidate.name.toLowerCase()) === 1)
    .map((candidate) => ({ display: mentionDisplayOf(candidate), token: formatMentionToken(candidate) }))
}

// Vị trí của mention nằm sát trước (Backspace) hoặc sát sau (Delete) con trỏ, để xóa nguyên cả mention một lần.
export function findMentionAtCaret(text, caret, mentions, direction) {
  const displays = [...new Set(mentions.map((mention) => mention.display.toLowerCase()))].sort((a, b) => b.length - a.length)
  const lowered = text.toLowerCase()
  for (const display of displays) {
    if (direction === 'backward') {
      const start = caret - display.length
      const isBoundaryBefore = start === 0 || !/[\p{L}\p{N}_@]/u.test(text[start - 1])
      const isBoundaryAfter = caret === text.length || !/[\p{L}\p{N}_]/u.test(text[caret])
      if (start >= 0 && lowered.slice(start, caret) === display && isBoundaryBefore && isBoundaryAfter) {
        return { start, end: caret }
      }
    } else {
      const end = caret + display.length
      const isBoundaryBefore = caret === 0 || !/[\p{L}\p{N}_@]/u.test(text[caret - 1])
      const isBoundaryAfter = end === text.length || !/[\p{L}\p{N}_]/u.test(text[end])
      if (lowered.slice(caret, end) === display && isBoundaryBefore && isBoundaryAfter) return { start: caret, end }
    }
  }
  return null
}

// Tách nội dung thành đoạn chữ và đoạn mention để vẽ chip; chữ thường không bao giờ được đưa vào v-html.
export function splitMentions(content) {
  const segments = []
  let lastIndex = 0
  for (const match of content.matchAll(TOKEN_PATTERN)) {
    if (match.index > lastIndex) segments.push({ type: 'text', text: content.slice(lastIndex, match.index) })
    segments.push({ type: 'mention', kind: KIND_OF_PREFIX[match[2]], name: match[1], id: Number(match[3]) })
    lastIndex = match.index + match[0].length
  }
  if (lastIndex < content.length) segments.push({ type: 'text', text: content.slice(lastIndex) })
  return segments
}

// Tìm chữ đang gõ sau dấu @ ngay trước con trỏ; trả về null khi con trỏ không nằm trong một mention đang gõ.
export function findActiveMention(text, caretPosition) {
  const beforeCaret = text.slice(0, caretPosition)
  const match = /(^|\s)@([^\s@\[\]]{0,30})$/.exec(beforeCaret)
  if (!match) return null
  const query = match[2]
  return { query, start: caretPosition - query.length - 1 }
}

export function suggestMentions({ query, members, roles, canMentionEveryone, currentUserId }) {
  const needle = query.toLowerCase()
  const matches = (name) => name.toLowerCase().includes(needle)
  const candidates = []
  if (canMentionEveryone && matches('everyone')) candidates.push({ kind: 'everyone', id: 0, name: 'everyone' })
  if (canMentionEveryone) {
    for (const role of roles) if (matches(role.name)) candidates.push({ kind: 'role', id: role.id, name: role.name })
  }
  for (const member of members) {
    if (member.userId !== currentUserId && matches(member.name)) {
      candidates.push({ kind: 'user', id: member.userId, name: member.name })
    }
  }
  return candidates.slice(0, MAXIMUM_SUGGESTIONS)
}
