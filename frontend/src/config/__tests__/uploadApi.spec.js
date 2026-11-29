import { beforeEach, describe, expect, it, vi } from 'vitest'

const postMock = vi.hoisted(() => vi.fn())
vi.mock('../apiClient', () => ({
  apiClient: { post: postMock },
}))

import { uploadImage } from '../uploadApi'

describe('uploadImage', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    global.fetch = vi.fn()
  })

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

  it('ném lỗi khi R2 trả trạng thái không thành công', async () => {
    postMock.mockResolvedValue({
      data: { uploadUrl: 'https://r2.example.com/signed', publicUrl: 'https://cdn.example.com/x.png' },
    })
    global.fetch.mockResolvedValue({ ok: false })

    const file = new File(['abc'], 'pic.png', { type: 'image/png' })
    await expect(uploadImage('IMAGE', file)).rejects.toThrow('The image upload failed.')
  })
})
