<script setup>
import CommunitySidebar from '../../../features/community/components/CommunitySidebar.vue'

defineProps({
  currentCommunity: { type: Object, default: null },
})
</script>

<template>
  <div class="sidebar-shell">
    <CommunitySidebar class="sidebar-shell__rail" :current-community="currentCommunity" />
    <div class="sidebar-shell__content">
      <slot />
    </div>
  </div>
</template>

<style scoped>
.sidebar-shell {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  gap: var(--s-5);
  align-items: start;
  max-width: var(--rail);
  margin: 0 auto;
  padding: var(--s-5) var(--s-5) 0;
}

/* Khớp với navbar 68px cộng khoảng đệm trên; sidebar dài hơn màn hình thì tự cuộn bên trong. */
.sidebar-shell__rail {
  position: sticky;
  top: 84px;
  max-height: calc(100vh - 100px);
  overflow-y: auto;
  overscroll-behavior: contain;
}

.sidebar-shell__content {
  min-width: 0;
}

/* Dưới 1100px sidebar nằm trong menu điện thoại của navbar. */
@media (max-width: 1100px) {
  .sidebar-shell {
    grid-template-columns: minmax(0, 1fr);
    padding-inline: 0;
  }

  .sidebar-shell__rail {
    display: none;
  }
}
</style>
