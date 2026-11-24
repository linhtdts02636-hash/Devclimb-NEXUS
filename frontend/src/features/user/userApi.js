import { apiClient } from '../../config/apiClient'

export async function fetchUserProfile(userId) {
  const response = await apiClient.get(`/users/${encodeURIComponent(userId)}`)
  return response.data
}

export async function updateMyProfile(profile) {
  const response = await apiClient.patch('/users/me', profile)
  return response.data
}
