<script setup>
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { useSidebarCounts } from '../sidebarCounts'

// Sidebar admin thật: mọi mục đều là RouterLink, active theo đúng route hiện tại.
const props = defineProps({
  counts: { type: Object, default: () => ({}) },
})

// Posts, Puzzles và Submissions chưa có trang quản lý thật nên chưa đưa vào sidebar (route vẫn giữ sẵn).
const ITEMS = [
  {
    key: 'overview',
    label: 'Overview',
    to: '/admin',
    icon: 'M4 20V10M10 20V4M16 20v-8M22 20H2',
  },
  {
    key: 'users',
    label: 'Users',
    to: '/admin/users',
    countKey: 'users',
    icon: 'M9 4.5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7M2.5 20c.6-3.5 3.3-5.5 6.5-5.5s5.9 2 6.5 5.5M17 11a3 3 0 1 0 0-6M21.5 19c-.3-2.2-1.6-3.8-3.5-4.5',
  },
  {
    key: 'communities',
    label: 'Communities',
    to: '/admin/communities',
    countKey: 'communities',
    icon: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18M3 12h18M12 3c3 3.2 3 14.8 0 18M12 3c-3 3.2-3 14.8 0 18',
  },
  {
    key: 'reports',
    label: 'Reports',
    to: '/admin/reports',
    // Số báo cáo đang chờ tự tải ở đây (không đi qua counts) để mọi trang admin đều thấy.
    pendingKey: 'reports',
    icon: 'M5 21V4M5 4h11l-2 4 2 4H5',
  },
  {
    key: 'appeals',
    label: 'Appeals',
    to: '/admin/appeals',
    pendingKey: 'appeals',
    icon: 'M12 3v18M5 7h14M5 7l-3 7a3 3 0 0 0 6 0zM19 7l-3 7a3 3 0 0 0 6 0z',
  },
]

const { pendingReports, refreshPendingReports, pendingAppeals, refreshPendingAppeals } = useSidebarCounts()
const pendingCounts = computed(() => ({ reports: pendingReports.value, appeals: pendingAppeals.value }))

onMounted(() => {
  refreshPendingReports()
  refreshPendingAppeals()
  window.addEventListener('admin-reports-changed', refreshPendingReports)
  window.addEventListener('admin-appeals-changed', refreshPendingAppeals)
})
onBeforeUnmount(() => {
  window.removeEventListener('admin-reports-changed', refreshPendingReports)
  window.removeEventListener('admin-appeals-changed', refreshPendingAppeals)
})

// Từ ngưỡng này trở lên rút gọn (12K, 1.2M) để số không làm tràn rail 200px; số đầy đủ nằm ở title.
const COMPACT_THRESHOLD = 10000

function toCount(value) {
  const count = Number(value)
  return Number.isFinite(count) ? count : 0
}

function formatCount(value) {
  const count = toCount(value)
  if (count < COMPACT_THRESHOLD) return count.toLocaleString('en-US')
  return count.toLocaleString('en-US', { notation: 'compact', maximumFractionDigits: 1 })
}

function fullCount(value) {
  return toCount(value).toLocaleString('en-US')
}
</script>

<template>
  <nav class="admin-sidebar" aria-label="Admin sections">
    <p class="rail-label">Platform</p>
    <ul class="rail-list">
      <li v-for="item in ITEMS" :key="item.key">
        <RouterLink :to="item.to" class="rail-item" exact-active-class="is-active">
          <svg class="rail-icon" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
            <path :d="item.icon" />
          </svg>
          <span class="rail-text">{{ item.label }}</span>
          <span v-if="item.countKey" class="rail-count" :title="fullCount(props.counts[item.countKey])">
            {{ formatCount(props.counts[item.countKey]) }}
          </span>
          <span v-else-if="item.pendingKey && pendingCounts[item.pendingKey] > 0" class="rail-pending" :aria-label="`${pendingCounts[item.pendingKey]} pending`">
            {{ formatCount(pendingCounts[item.pendingKey]) }}
          </span>
        </RouterLink>
      </li>
    </ul>
  </nav>
</template>

<style scoped>
.admin-sidebar {
  position: sticky;
  top: 92px;
  align-self: start;
  min-width: 0;
}

.rail-label {
  padding: 0 var(--s-3);
  margin-bottom: var(--s-2);
  font: 400 11px var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.rail-list {
  display: grid;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.rail-item {
  display: flex;
  align-items: center;
  width: 100%;
  height: 38px;
  gap: var(--s-2);
  padding: 0 var(--s-3);
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx2);
  text-align: left;
  border-radius: var(--r-sm);
  transition: background 0.2s var(--ease), color 0.2s var(--ease);
}

.rail-item.is-active {
  color: var(--tx);
  background: var(--s2);
  box-shadow: inset 2px 0 0 var(--ac);
}

.rail-item:hover {
  color: var(--tx);
  background: var(--s2);
}

.rail-icon {
  width: 16px;
  height: 16px;
  flex: none;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.rail-text {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rail-pending {
  margin-left: auto;
  padding: 0 var(--s-2);
  font: 400 11px var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--warn);
  background: color-mix(in srgb, var(--warn) 14%, transparent);
  border-radius: 999px;
}

.rail-count {
  margin-left: auto;
  font: 400 11px var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx2);
}

@media (max-width: 820px) {
  .admin-sidebar {
    position: static;
  }

  .rail-label {
    display: none;
  }

  .rail-list {
    display: flex;
    overflow-x: auto;
    padding-bottom: 2px;
  }

  .rail-item {
    width: auto;
    flex: none;
    white-space: nowrap;
  }
}
</style>
