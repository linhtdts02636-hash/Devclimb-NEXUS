import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const postMock = vi.hoisted(() => vi.fn())
vi.mock('../apiClient', () => ({ apiClient: { post: postMock } }))

import { uploadImage } from '../uploadApi'

// KH-UI-03. Ghi chú đối chiếu với mô tả test case: helper không gửi FormData mà PUT thẳng file lên link ký sẵn của R2,
// nên "đúng header" ở đây nghĩa là Content-Type của file và không có Authorization.
describe('uploadImage request contract', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue({ ok: true }))
    postMock.mockResolvedValue({ data: { uploadUrl: 'https://r2.example.com/signed', publicUrl: 'https://cdn.example.com/a.png' } })
  })

  afterEach(() => {
    vi.unstubAllGlobals()
  })

  it('never sends the Firebase Authorization header to the signed R2 link', async () => {
    await uploadImage('IMAGE', new File(['x'], 'a.png', { type: 'image/png' }))

    const [, options] = fetch.mock.calls[0]
    expect(Object.keys(options.headers)).toEqual(['Content-Type'])
  })

  it('sends the file itself as the body, not a FormData wrapper', async () => {
    const file = new File(['x'], 'a.png', { type: 'image/png' })

    await uploadImage('IMAGE', file)

    expect(fetch.mock.calls[0][1].body).toBe(file)
    expect(fetch.mock.calls[0][1].body).not.toBeInstanceOf(FormData)
  })

  it('declares the real type and size of the file to the backend before uploading', async () => {
    await uploadImage('BANNER', new File(['12345'], 'b.webp', { type: 'image/webp' }))

    expect(postMock).toHaveBeenCalledWith('/uploads/image', { purpose: 'BANNER', contentType: 'image/webp', size: 5 })
  })

  it('does not touch R2 when the backend rejects the file', async () => {
    postMock.mockRejectedValue(Object.assign(new Error('rejected'), { response: { status: 400 } }))

    await expect(uploadImage('IMAGE', new File(['x'], 'a.exe', { type: 'application/zip' }))).rejects.toThrow('rejected')

    expect(fetch).not.toHaveBeenCalled()
  })

  it('throws a clear error when R2 refuses the upload', async () => {
    fetch.mockResolvedValue({ ok: false })

    await expect(uploadImage('IMAGE', new File(['x'], 'a.png', { type: 'image/png' }))).rejects.toThrow(
      'The image upload failed.',
    )
  })

  it('lets a network failure during the PUT reach the caller', async () => {
    fetch.mockRejectedValue(new TypeError('Failed to fetch'))

    await expect(uploadImage('IMAGE', new File(['x'], 'a.png', { type: 'image/png' }))).rejects.toThrow('Failed to fetch')
  })
})
