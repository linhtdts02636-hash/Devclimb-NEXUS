import { apiClient } from './apiClient'

/** Xin link ký sẵn từ backend rồi đẩy thẳng file lên R2; trả về URL công khai để lưu. */
export async function uploadImage(purpose, file) {
  const response = await apiClient.post('/uploads/image', {
    purpose,
    contentType: file.type,
    size: file.size,
  })
  const { uploadUrl, publicUrl } = response.data
  // Dùng fetch thay vì apiClient vì link R2 đã tự mang chữ ký, không được gắn thêm header Authorization của Firebase.
  const uploadResponse = await fetch(uploadUrl, { method: 'PUT', headers: { 'Content-Type': file.type }, body: file })
  if (!uploadResponse.ok) {
    throw new Error('The image upload failed.')
  }
  return publicUrl
}
