<script setup>
// Khung Inbox dùng chung cho các trang duyệt: chưa chọn dòng thì danh sách rộng, chọn dòng thì chia đôi với khung chi tiết.
defineProps({
  detailOpen: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
})
</script>

<template>
  <div class="split" :class="{ 'split--wide': !detailOpen }" :data-detail="detailOpen ? 'open' : 'closed'">
    <div class="list" :aria-busy="busy">
      <slot name="empty" />
      <div class="rows"><slot name="rows" /></div>
      <slot name="pager" />
    </div>
    <article v-if="detailOpen" class="detail"><slot name="detail" /></article>
  </div>
</template>

<style scoped>
.split {
  display: grid;
  grid-template-columns: minmax(260px, 1fr) minmax(0, 2fr);
  gap: var(--s-3);
  align-items: start;
}

.split--wide {
  grid-template-columns: 1fr;
}

.list,
.detail {
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.list {
  overflow: hidden;
}

.rows {
  max-height: calc(100vh - 360px);
  min-height: 240px;
  overflow-y: auto;
}

.detail {
  position: sticky;
  top: calc(var(--s-5) + 56px);
  display: grid;
  gap: var(--s-4);
  padding: var(--s-5);
}

@media (max-width: 820px) {
  .split {
    grid-template-columns: 1fr;
  }

  .split[data-detail='open'] .list {
    display: none;
  }

  .detail {
    position: static;
  }

  .rows {
    max-height: none;
  }
}
</style>
