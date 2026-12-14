import { ref } from 'vue'
import { appealApi } from './appealApi'

// Số cảnh cáo còn hiệu lực của người đang đăng nhập, dùng chung cho navbar và trang /appeal.
export const activeWarningCount = ref(0)
let isLoaded = false

export function setActiveWarningCount(count) {
  activeWarningCount.value = count
  isLoaded = true
}

// Chỉ tải một lần mỗi phiên: navbar được dựng lại ở mọi trang nhưng số này hiếm khi đổi.
export async function loadActiveWarningCount() {
  if (isLoaded) return
  isLoaded = true
  try {
    setActiveWarningCount((await appealApi.listMine()).length)
  } catch {
    // Chỉ là gợi ý trên navbar: lỗi mạng thì thử lại ở lần dựng navbar sau.
    isLoaded = false
  }
}

export function forgetActiveWarnings() {
  activeWarningCount.value = 0
  isLoaded = false
}
