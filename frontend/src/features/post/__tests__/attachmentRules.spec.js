import { describe, expect, it } from 'vitest'
import { describeAttachmentProblem, isImageFile, MAXIMUM_FILE_BYTES, MAXIMUM_IMAGE_BYTES } from '../attachmentRules'
import { formatFileSize } from '../fileSize'

describe('attachmentRules & fileSize', () => {
  it('nhận diện đúng file ảnh và từ chối phần mở rộng nguy hiểm', () => {
    expect(isImageFile({ name: 'photo.PNG' })).toBe(true)
    expect(isImageFile({ name: 'notes.pdf' })).toBe(false)

    expect(describeAttachmentProblem({ name: 'hack.exe', size: 100 }, true)).toContain('not allowed')
    expect(describeAttachmentProblem({ name: 'icon.svg', size: 100 }, true)).toContain('not allowed')
  })

  it('chặn file không phải ảnh khi thiếu quyền ATTACH_FILES', () => {
    expect(describeAttachmentProblem({ name: 'notes.pdf', size: 100 }, false)).toContain('only attach images')
    expect(describeAttachmentProblem({ name: 'notes.pdf', size: 100 }, true)).toBe('')
  })

  it('kiểm tra file rỗng và giới hạn dung lượng 5 MB / 20 MB', () => {
    expect(describeAttachmentProblem({ name: 'a.png', size: 0 }, false)).toContain('empty')
    expect(describeAttachmentProblem({ name: 'a.png', size: MAXIMUM_IMAGE_BYTES + 1 }, true)).toContain('5 MB')
    expect(describeAttachmentProblem({ name: 'a.zip', size: MAXIMUM_FILE_BYTES + 1 }, true)).toContain('20 MB')
    expect(describeAttachmentProblem({ name: 'a.png', size: MAXIMUM_IMAGE_BYTES }, false)).toBe('')
  })

  it('định dạng dung lượng B, KB, MB gọn gàng', () => {
    expect(formatFileSize(512)).toBe('512 B')
    expect(formatFileSize(2048)).toBe('2 KB')
    expect(formatFileSize(1.5 * 1024 * 1024)).toBe('1.5 MB')
  })
})
