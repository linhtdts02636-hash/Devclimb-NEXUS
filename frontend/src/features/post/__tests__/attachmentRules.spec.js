import { describe, expect, it } from 'vitest'
import { describeAttachmentProblem, isImageFile, MAXIMUM_FILE_BYTES, MAXIMUM_IMAGE_BYTES } from '../attachmentRules'
import { formatFileSize } from '../fileSize'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('attachmentRules & fileSize', () => {
  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('nhận diện đúng file ảnh và từ chối phần mở rộng nguy hiểm', () => {
    expect(isImageFile({ name: 'photo.PNG' })).toBe(true)
    expect(isImageFile({ name: 'notes.pdf' })).toBe(false)

    expect(describeAttachmentProblem({ name: 'hack.exe', size: 100 }, true)).toContain('not allowed')
    expect(describeAttachmentProblem({ name: 'icon.svg', size: 100 }, true)).toContain('not allowed')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('chặn file không phải ảnh khi thiếu quyền ATTACH_FILES', () => {
    expect(describeAttachmentProblem({ name: 'notes.pdf', size: 100 }, false)).toContain('only attach images')
    expect(describeAttachmentProblem({ name: 'notes.pdf', size: 100 }, true)).toBe('')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('kiểm tra file rỗng và giới hạn dung lượng 5 MB / 20 MB', () => {
    expect(describeAttachmentProblem({ name: 'a.png', size: 0 }, false)).toContain('empty')
    expect(describeAttachmentProblem({ name: 'a.png', size: MAXIMUM_IMAGE_BYTES + 1 }, true)).toContain('5 MB')
    expect(describeAttachmentProblem({ name: 'a.zip', size: MAXIMUM_FILE_BYTES + 1 }, true)).toContain('20 MB')
    expect(describeAttachmentProblem({ name: 'a.png', size: MAXIMUM_IMAGE_BYTES }, false)).toBe('')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('định dạng dung lượng B, KB, MB gọn gàng', () => {
    expect(formatFileSize(512)).toBe('512 B')
    expect(formatFileSize(2048)).toBe('2 KB')
    expect(formatFileSize(1.5 * 1024 * 1024)).toBe('1.5 MB')
  })
})
