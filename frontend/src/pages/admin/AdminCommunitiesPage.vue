<script setup>
import { ref } from 'vue'
import AdminLayout from '../../features/admin/components/AdminLayout.vue'
import AdminModerationList from '../../features/admin/components/AdminModerationList.vue'

// Sidebar hiển thị tổng của mục đang xem, lấy từ response danh sách.
const counts = ref({})
</script>

<template>
  <AdminLayout :counts="counts" load-counts>
    <AdminModerationList kind="community" @total="counts = { communities: $event }" />
  </AdminLayout>
</template>
