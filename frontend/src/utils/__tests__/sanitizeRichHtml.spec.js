// @vitest-environment jsdom
import { describe, expect, it } from 'vitest'
import { isRichHtml, sanitizeRichHtml } from '../sanitizeRichHtml'

// Kiểm thử bộ nhận diện và lọc HTML an toàn cho nội dung bài viết.
describe('sanitizeRichHtml', () => {
  it('phân biệt đúng văn bản thường và HTML từ trình soạn thảo', () => {
    expect(isRichHtml('Hello @[Alex](u:7)!')).toBe(false)
    expect(isRichHtml('<p>Hello <strong>world</strong></p>')).toBe(true)
    expect(isRichHtml('<pre><code>const x = 1</code></pre>')).toBe(true)
  })

  it('giữ lại các thẻ định dạng, codeblock và căn lề hợp lệ', () => {
    const input =
      '<h2 style="text-align: center">Title</h2><p><u>Under</u> <a href="https://devclimb.io">link</a></p><pre><code>let a = 1;</code></pre>'
    const output = sanitizeRichHtml(input)

    expect(output).toContain('<h2 style="text-align: center;">Title</h2>')
    expect(output).toContain('<u>Under</u>')
    expect(output).toContain('href="https://devclimb.io"')
    expect(output).toContain('rel="noopener noreferrer"')
    expect(output).toContain('<pre><code>let a = 1;</code></pre>')
  })

  it('loại bỏ script, thuộc tính sự kiện và liên kết javascript:', () => {
    const dirty =
      '<p onclick="alert(1)">Text</p><script>alert(2)</script><a href="javascript:alert(3)">bad</a><img src="javascript:alert(4)">'
    const clean = sanitizeRichHtml(dirty)

    expect(clean).not.toContain('<script')
    expect(clean).not.toContain('onclick')
    expect(clean).not.toContain('javascript:')
    expect(clean).not.toContain('<img')
    expect(clean).toContain('<p>Text</p>')
  })

  it('chuyển thẻ span[data-mention] và token @[...] thành chip/link .mention an toàn', () => {
    const input =
      '<p>Hi <span class="mention" data-mention="@[Alex Thorne](u:7)">@Alex Thorne</span> and @[everyone](e:0)</p>'
    const output = sanitizeRichHtml(input)

    expect(output).toContain('<a class="mention" href="/user/7">@Alex Thorne</a>')
    expect(output).toContain('<span class="mention">@everyone</span>')
  })
})
