<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { checkMaintenanceAccess, forgetMaintenanceStatus } from './router/guards/maintenanceGuard'

const MAINTENANCE_POLL_MILLISECONDS = 30000

const router = useRouter()
let pollTimer = null

// Người đang mở sẵn một trang sẽ không có điều hướng hay lệnh gọi API nào để bị chặn,
// nên định kỳ hỏi lại trạng thái bảo trì và đẩy họ sang trang bảo trì ngay khi admin bật.
async function enforceMaintenance() {
  if (document.hidden) return
  forgetMaintenanceStatus()
  const destination = router.currentRoute.value
  const result = await checkMaintenanceAccess(destination)
  if (typeof result === 'string') router.replace(result)
}

onMounted(() => {
  pollTimer = window.setInterval(enforceMaintenance, MAINTENANCE_POLL_MILLISECONDS)
  document.addEventListener('visibilitychange', enforceMaintenance)
})

onBeforeUnmount(() => {
  if (pollTimer) window.clearInterval(pollTimer)
  document.removeEventListener('visibilitychange', enforceMaintenance)
})
</script>

<template>
  <RouterView />
</template>
