<script setup>
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { useSidebarCounts } from '../sidebarCounts'

const MAXIMUM_BADGE_COUNT = 99

const { pendingReports, refreshPendingReports } = useSidebarCounts()

const badgeLabel = computed(() => (pendingReports.value > MAXIMUM_BADGE_COUNT ? `${MAXIMUM_BADGE_COUNT}+` : String(pendingReports.value)))
const accessibleLabel = computed(() => (pendingReports.value > 0 ? `Admin, ${pendingReports.value} pending reports` : 'Admin'))

onMounted(() => {
  refreshPendingReports()
  window.addEventListener('admin-reports-changed', refreshPendingReports)
})

onBeforeUnmount(() => window.removeEventListener('admin-reports-changed', refreshPendingReports))
</script>

<template>
  <RouterLink to="/admin" class="admin-nav-button" :aria-label="accessibleLabel">
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path d="M12 3 4 6v6c0 4.5 3.2 8 8 9 4.8-1 8-4.5 8-9V6z" />
      <path d="m9 12 2 2 4-4" />
    </svg>
    <span v-if="pendingReports > 0" class="pending-badge">{{ badgeLabel }}</span>
    <span class="tip" aria-hidden="true">Admin</span>
  </RouterLink>
</template>

<style scoped>
.admin-nav-button {
  position: relative;
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: var(--r-sm);
  color: var(--tx2);
  transition: background 0.2s var(--ease), color 0.2s var(--ease);
}

.admin-nav-button:hover,
.admin-nav-button.router-link-active {
  background: var(--s2);
  color: var(--tx);
}

svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.pending-badge {
  position: absolute;
  top: 4px;
  right: 3px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  border-radius: 9px;
  background: var(--bad);
  color: var(--on-bad);
  font: 600 11px/17px var(--f-head);
  text-align: center;
}

.tip {
  position: absolute;
  top: calc(100% + 6px);
  left: 50%;
  z-index: 50;
  padding: 4px var(--s-2);
  font-size: var(--t-xs);
  color: var(--tx);
  white-space: nowrap;
  background: var(--s3);
  border: 1px solid var(--line2);
  border-radius: 6px;
  opacity: 0;
  pointer-events: none;
  transform: translateX(-50%);
  transition: opacity 0.15s var(--ease);
}

.admin-nav-button:hover .tip,
.admin-nav-button:focus-visible .tip {
  opacity: 1;
}
</style>
