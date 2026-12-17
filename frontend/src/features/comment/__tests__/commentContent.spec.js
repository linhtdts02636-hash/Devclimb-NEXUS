// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { commentToDisplayHtml, commentToEditorHtml, commentToPlainText, isCommentEmpty } from '../commentContent'

// Kiểm tra chuyển đổi giữa HTML comment và text thuần, escape script/attribute
// nguy hiểm, lấy text cho nhãn báo cáo và nhận diện nội dung rỗng.
describe('commentContent', () => {
  it('đổi comment chữ thuần cũ sang HTML có escape và xuống dòng', () => {
    expect(commentToEditorHtml('a <b> & c\nd')).toBe('<p>a &lt;b&gt; &amp; c<br>d</p>')
  })

  it('giữ nguyên HTML mới của trình soạn thảo khi nạp để sửa', () => {
    expect(commentToEditorHtml('<p>hi <strong>x</strong></p>')).toBe('<p>hi <strong>x</strong></p>')
  })

  it('lọc script và thuộc tính nguy hiểm khi hiển thị', () => {
    const html = commentToDisplayHtml('<p onclick="x()">ok</p><script>alert(1)</script>')
    expect(html).not.toContain('script')
    expect(html).not.toContain('onclick')
    expect(html).toContain('ok')
  })

  it('không chạy HTML chèn trong comment chữ thuần', () => {
    expect(commentToDisplayHtml('plain <img src=x onerror=alert(1)>')).not.toContain('<img')
  })

  it('lấy chữ thuần từ HTML cho nhãn báo cáo', () => {
    expect(commentToPlainText('<p>Hello <em>there</em></p><p>again &amp; more</p>')).toBe('Hello there again & more')
  })

  it('coi "<p></p>" là rỗng nhưng ảnh thì không', () => {
    expect(isCommentEmpty('<p></p>')).toBe(true)
    expect(isCommentEmpty('<p> </p>')).toBe(true)
    expect(isCommentEmpty('<p>x</p>')).toBe(false)
    expect(isCommentEmpty('<p><img src="https://a/b.png"></p>')).toBe(false)
  })
})
