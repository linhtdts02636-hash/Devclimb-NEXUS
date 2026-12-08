<script setup>
import UserNavbar from '../../../components/layouts/user/UserNavbar.vue'
import AdminSidebar from './AdminSidebar.vue'

// Khung chung cho Overview và 5 trang quản lý: navbar + rail 200px + panel nội dung.
defineProps({
  counts: { type: Object, default: () => ({}) },
})
</script>

<template>
  <UserNavbar />
  <main class="admin-page">
    <div class="admin-layout">
      <AdminSidebar :counts="counts" />
      <div class="admin-panel">
        <slot />
      </div>
    </div>
  </main>
</template>
