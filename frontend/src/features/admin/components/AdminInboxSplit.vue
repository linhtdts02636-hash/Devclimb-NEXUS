<script setup>
// Khung danh sách rộng dùng chung cho các trang duyệt; chi tiết mở trong hộp thoại do từng trang tự dựng.
defineProps({
  busy: { type: Boolean, default: false },
})
</script>

<template>
  <div class="list" :aria-busy="busy">
    <slot name="empty" />
    <div class="rows"><slot name="rows" /></div>
    <slot name="pager" />
  </div>
</template>

<style scoped>
.list {
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.rows {
  max-height: calc(100vh - 360px);
  min-height: 240px;
  overflow-y: auto;
}
</style>
