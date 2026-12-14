import { defineStore } from 'pinia'
import { ref } from 'vue'
import { fetchRibbonAnnouncements } from './announcementApi'

// Cache ribbon dùng chung cho mọi navbar: chuyển trang không gọi lại API liên tục.
export const useAnnouncementStore = defineStore('announcement', () => {
  const ribbonItems = ref([])
  const ribbonLoaded = ref(false)
  const isLoadingRibbon = ref(false)
  let inflight = null

  async function loadRibbon(force = false) {
    if (!force && ribbonLoaded.value) return ribbonItems.value
    if (inflight) return inflight

    isLoadingRibbon.value = true
    inflight = fetchRibbonAnnouncements()
      .then((items) => {
        ribbonItems.value = Array.isArray(items) ? items : []
        ribbonLoaded.value = true
        return ribbonItems.value
      })
      .catch(() => {
        // Ribbon không được làm hỏng navbar khi API lỗi; lần mở trang sau sẽ thử lại.
        ribbonLoaded.value = true
        return ribbonItems.value
      })
      .finally(() => {
        isLoadingRibbon.value = false
        inflight = null
      })
    return inflight
  }

  function refreshRibbon() {
    ribbonLoaded.value = false
    return loadRibbon(true)
  }

  return { ribbonItems, ribbonLoaded, isLoadingRibbon, loadRibbon, refreshRibbon }
})
