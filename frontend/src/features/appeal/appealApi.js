import { apiClient } from '../../config/apiClient'

export const appealApi = {
  async listMine() {
    const response = await apiClient.get('/appeals/mine')
    return response.data
  },
  async create({ warnId, content }) {
    await apiClient.post('/appeals', { warnId, content })
  },
}
