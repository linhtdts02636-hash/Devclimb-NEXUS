import { beforeEach, describe, expect, it, vi } from 'vitest'

const postMock = vi.hoisted(() => vi.fn())
// Mục mock thay thế dependency chia sẻ, ổn định dữ liệu/API cho từng kịch bản.
vi.mock('../apiClient', () => ({
  apiClient: { post: postMock },
}))

import { uploadImage } from '../uploadApi'

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe('uploadImage', () => {
  // Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
  beforeEach(() => {
    vi.clearAllMocks()
    global.fetch = vi.fn()
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('xin presigned URL từ /uploads/image, PUT file lên R2 và trả về publicUrl', async () => {
    postMock.mockResolvedValue({
      data: {
        uploadUrl: 'https://r2.example.com/signed',
        publicUrl: 'https://cdn.example.com/users/avatars/1/pic.png',
      },
    })
    global.fetch.mockResolvedValue({ ok: true })

    const file = new File(['abc'], 'pic.png', { type: 'image/png' })
    const result = await uploadImage('AVATAR', file)

    expect(postMock).toHaveBeenCalledWith('/uploads/image', {
      purpose: 'AVATAR',
      contentType: 'image/png',
      size: 3,
    })
    expect(global.fetch).toHaveBeenCalledWith('https://r2.example.com/signed', {
      method: 'PUT',
      headers: { 'Content-Type': 'image/png' },
      body: file,
    })
    expect(result).toBe('https://cdn.example.com/users/avatars/1/pic.png')
  })

  // Thiết lập: chuẩn bị dữ liệu, props và mock phù hợp kịch bản. Hành động: thực thi luồng được mô tả trong body test. Kỳ vọng: các assertion xác nhận kết quả và trạng thái mong đợi.
  it('ném lỗi khi R2 trả trạng thái không thành công', async () => {
    postMock.mockResolvedValue({
      data: { uploadUrl: 'https://r2.example.com/signed', publicUrl: 'https://cdn.example.com/x.png' },
    })
    global.fetch.mockResolvedValue({ ok: false })

    const file = new File(['abc'], 'pic.png', { type: 'image/png' })
    await expect(uploadImage('IMAGE', file)).rejects.toThrow('The image upload failed.')
  })
})
