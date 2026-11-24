import axios from 'axios'
import { apiClient } from '../../config/apiClient'

// Profile công khai không gắn Firebase token và không đi qua /api (vốn yêu cầu đăng nhập).
const publicClient = axios.create()

export async function fetchUserProfile(userId) {
  const response = await publicClient.get(`/public/users/${encodeURIComponent(userId)}`)
  return response.data
}

export async function updateMyProfile(profile) {
  const response = await apiClient.patch('/users/me', profile)
  return response.data
}

/** Xin link ký sẵn từ backend rồi đẩy thẳng file đã cắt lên R2; trả về URL công khai để lưu vào profile. */
export async function uploadProfileImage(purpose, file) {
  const response = await apiClient.post('/uploads/profile-image', {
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
