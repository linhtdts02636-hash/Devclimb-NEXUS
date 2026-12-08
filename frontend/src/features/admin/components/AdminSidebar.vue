<script setup>
// Sidebar admin thật: mọi mục đều là RouterLink, active theo đúng route hiện tại.
const props = defineProps({
  counts: { type: Object, default: () => ({}) },
})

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
    key: 'posts',
    label: 'Posts',
    to: '/admin/posts',
    countKey: 'posts',
    icon: 'M6 3h8l4 4v14H6zM14 3v5h5M9 12h6M9 16h6',
  },
  {
    key: 'puzzles',
    label: 'Puzzles',
    to: '/admin/puzzles',
    countKey: 'puzzles',
    icon: 'M10 4a2 2 0 1 1 4 0v1h3a1 1 0 0 1 1 1v3h1a2 2 0 1 1 0 4h-1v3a1 1 0 0 1-1 1h-3v1a2 2 0 1 1-4 0v-1H7a1 1 0 0 1-1-1v-3H5a2 2 0 1 1 0-4h1V6a1 1 0 0 1 1-1h3z',
  },
  {
    key: 'submissions',
    label: 'Submissions',
    to: '/admin/submissions',
    countKey: 'submissions',
    icon: 'M4 5h16v14H4zM8 9l3 3-3 3M13 15h4',
  },
]

// Format số theo en-US để khớp phần còn lại của dashboard.
function formatCount(value) {
  const count = Number(value)
  return (Number.isFinite(count) ? count : 0).toLocaleString('en-US')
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
          <span v-if="item.countKey" class="rail-count">
            {{ formatCount(props.counts[item.countKey]) }}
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
