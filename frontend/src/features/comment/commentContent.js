import { mentionsToPlainText } from '../post/mentions'
import { isRichHtml, sanitizeRichHtml } from '../../utils/sanitizeRichHtml'

// Comment cũ là văn bản thuần, comment mới là HTML từ trình soạn thảo; các hàm này gộp hai dạng về một cách xử lý.

function escapeHtml(text) {
  return text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

function plainTextToHtml(text) {
  return text
    .split(/\n{2,}/)
    .map((paragraph) => `<p>${escapeHtml(paragraph).replace(/\n/g, '<br>')}</p>`)
    .join('')
}

// HTML để nạp vào trình soạn thảo khi sửa comment.
export function commentToEditorHtml(content) {
  const raw = content ?? ''
  return isRichHtml(raw) ? raw : plainTextToHtml(raw)
}

// HTML đã lọc để hiển thị; luôn qua bộ lọc vì comment lưu HTML thô.
export function commentToDisplayHtml(content) {
  return sanitizeRichHtml(commentToEditorHtml(content))
}

// Chữ thuần dùng cho nhãn báo cáo và nơi không vẽ được định dạng.
export function commentToPlainText(content) {
  const raw = content ?? ''
  if (!isRichHtml(raw)) return mentionsToPlainText(raw)
  const withBreaks = raw.replace(/<\/(p|h[1-6]|li|blockquote|pre)>|<br\s*\/?>/gi, ' ')
  const text = withBreaks.replace(/<[^>]*>/g, '')
  const decoded = new DOMParser().parseFromString(text, 'text/html').documentElement.textContent ?? ''
  return mentionsToPlainText(decoded).replace(/\s+/g, ' ').trim()
}

// Trình soạn thảo trống vẫn trả về "<p></p>", nên phải bóc thẻ mới biết có chữ hay không.
export function isCommentEmpty(html) {
  if (/<img\b/i.test(html ?? '')) return false
  return commentToPlainText(html).length === 0
}
