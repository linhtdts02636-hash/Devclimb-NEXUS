<script setup>
import { useRoute } from 'vue-router'
import AdminLayout from '../../features/admin/components/AdminLayout.vue'
import AdminPageHeader from '../../features/admin/components/AdminPageHeader.vue'

// Posts, Puzzles và Submissions chưa có endpoint admin; route chỉ báo rõ thay vì rơi vào trang 404.
const route = useRoute()
</script>

<template>
  <AdminLayout load-counts>
    <AdminPageHeader :title="route.meta.adminTitle" />
    <div class="state" role="status">
      <h2>Not available yet</h2>
      <p>Managing {{ route.meta.adminTitle.toLowerCase() }} from the admin panel is planned for a later release.</p>
      <RouterLink class="btn" to="/admin">Back to overview</RouterLink>
    </div>
  </AdminLayout>
</template>

<style scoped>
.state {
  display: grid;
  gap: var(--s-3);
  justify-items: center;
  padding: var(--s-7) var(--s-5);
  text-align: center;
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.state h2 {
  font: 500 var(--t-lg) var(--f-head);
  color: var(--tx);
}
</style>
