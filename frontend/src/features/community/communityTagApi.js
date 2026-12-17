import { apiClient } from '../../config/apiClient'

const communityPath = (name) => `/communities/${encodeURIComponent(name)}`

/** Danh mục tag community; backend chuẩn hóa chữ thường và dấu gạch ngang, sắp xếp theo độ phổ biến. */
export async function fetchCommunityTags(search = '') {
  const response = await apiClient.get('/community-tags', {
    params: search ? { search } : undefined,
  })
  return response.data
}

/** Tag đang gắn với một community. Community riêng tư chỉ trả cho thành viên. */
export async function fetchCommunityTagList(name) {
  const response = await apiClient.get(`${communityPath(name)}/tags`)
  return response.data
}

/** Thay toàn bộ tag của community. Chỉ owner được gọi. */
export async function updateCommunityTags(name, tags) {
  const response = await apiClient.put(`${communityPath(name)}/tags`, { tags })
  return response.data
}
