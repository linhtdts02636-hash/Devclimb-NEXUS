<script setup>
import { computed, onMounted } from 'vue'
import UserNavbar from '../../../components/layouts/user/UserNavbar.vue'
import { useSidebarCounts } from '../sidebarCounts'
import AdminSidebar from './AdminSidebar.vue'

// Khung chung cho Overview và các trang quản lý: navbar + rail 200px + panel nội dung.
const props = defineProps({
  counts: { type: Object, default: () => ({}) },
  // Trang chỉ biết tổng của chính nó thì bật cờ này để sidebar tự lấy số của các mục còn lại.
  loadCounts: { type: Boolean, default: false },
})

const { sharedCounts, refreshCounts } = useSidebarCounts()
const sidebarCounts = computed(() => ({ ...sharedCounts.value, ...props.counts }))

onMounted(() => {
  if (props.loadCounts) refreshCounts()
})
</script>

<template>
  <UserNavbar />
  <main class="admin-page">
    <div class="admin-layout">
      <AdminSidebar :counts="sidebarCounts" />
      <div class="admin-panel">
        <slot />
      </div>
    </div>
  </main>
</template>
