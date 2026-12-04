<script setup>
import { computed } from 'vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import CommunitySidebar from '../../features/community/components/CommunitySidebar.vue'
import HomeGreeting from '../../features/home/components/HomeGreeting.vue'
import HomeRightRail from '../../features/home/components/HomeRightRail.vue'
import { useAuthStore } from '../../stores/authStore'

const authStore = useAuthStore()
const displayName = computed(() => authStore.profile?.name || 'Khoa')
</script>

<template>
  <div class="home-page">
    <UserNavbar />

    <div class="wrap">
      <CommunitySidebar class="left-rail" />

      <main>
        <HomeGreeting :display-name="displayName" />

        <div class="feed-wrap">
          <!-- Khu vực feed trống chờ kết nối API thật từ backend. -->
          <div class="feed" role="feed">
            <p class="empty">Feed is ready to connect to the backend.</p>
          </div>
        </div>
      </main>

      <HomeRightRail
        :is-returning="true"
        :registered-contests="{}"
        :suggested-communities="[]"
        :joined-communities="{}"
      />
    </div>
  </div>
</template>

<style scoped>
.wrap {
  max-width: var(--rail);
  margin: 0 auto;
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr) 300px;
  gap: var(--s-6);
  padding: var(--s-5);
  align-items: start;
}

.wrap.solo {
  grid-template-columns: minmax(0, 1fr);
  max-width: 720px;
}

.wrap.nol {
  grid-template-columns: minmax(0, 1fr) 300px;
  max-width: 1040px;
}

main {
  min-width: 0;
}

.setupbar {
  display: flex;
  align-items: center;
  gap: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  padding: var(--s-3) var(--s-4);
  margin-bottom: var(--s-4);
  font-size: var(--t-sm);
}

.setup-txt {
  display: flex;
  align-items: center;
  gap: var(--s-3);
  flex-wrap: wrap;
}

.setupbar .prog {
  display: inline-flex;
  gap: 4px;
}

.setupbar .prog i {
  width: 20px;
  height: 4px;
  border-radius: 2px;
  background: var(--s3);
}

.setupbar .prog i.on {
  background: var(--ac);
}

.setupbar .btn {
  margin-left: auto;
}

.ann {
  display: flex;
  gap: var(--s-3);
  align-items: flex-start;
  background: var(--ac-soft);
  border-radius: var(--r);
  padding: var(--s-3) var(--s-4);
  font-size: var(--t-sm);
  margin-bottom: var(--s-4);
}

.ann > svg {
  color: var(--ac);
  margin-top: 2px;
}

.ann b {
  font-weight: 600;
}

.ann .btn {
  margin: -4px -6px 0 auto;
}

.ftabs {
  display: flex;
  gap: 2px;
  border-bottom: 1px solid var(--line);
  margin-bottom: var(--s-4);
  overflow-x: auto;
  scrollbar-width: none;
}

.ftab {
  height: 38px;
  padding: 0 var(--s-3);
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx2);
  position: relative;
  white-space: nowrap;
  transition: color 0.15s;
}

.ftab:hover {
  color: var(--tx);
}

.ftab[aria-selected='true'] {
  color: var(--tx);
}

.ftab[aria-selected='true']::after {
  content: '';
  position: absolute;
  left: var(--s-2);
  right: var(--s-2);
  bottom: -1px;
  height: 2px;
  background: var(--ac);
}

.feed {
  display: grid;
  min-width: 0;
  gap: var(--s-6);
}

.feed-section {
  display: grid;
  min-width: 0;
  gap: var(--s-3);
}

.feed-section > * {
  min-width: 0;
  max-width: 100%;
}

.section-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: var(--s-3);
}

.section-head h2 {
  font: 500 var(--t-lg) / 1.3 var(--f-head);
  letter-spacing: -0.01em;
}

.section-count {
  color: var(--tx2);
  font: 400 var(--t-xs) var(--f-mono);
  font-variant-numeric: tabular-nums;
}

.empty {
  text-align: center;
  color: var(--tx2);
  font-size: var(--t-sm);
  padding: var(--s-7) var(--s-4);
  border: 1px dashed var(--line2);
  border-radius: var(--r);
}

.prev {
  position: fixed;
  left: var(--s-4);
  bottom: var(--s-4);
  z-index: 45;
  display: flex;
  align-items: center;
  gap: 2px;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 999px;
  padding: 3px;
  box-shadow: var(--sh-pop);
  font: 400 var(--t-xs) var(--f-mono);
}

.prev span {
  padding: 0 var(--s-2) 0 var(--s-3);
  color: var(--tx2);
}

.prev button {
  height: 26px;
  padding: 0 var(--s-3);
  border-radius: 999px;
  color: var(--tx2);
}

.prev button:hover {
  color: var(--tx);
}

.prev button[aria-pressed='true'] {
  background: var(--ac-soft);
  color: var(--ac);
}

/* Giữ thanh điều hướng trái cố định khớp với chiều cao navbar (68px) + padding trên (24px). */
.left-rail {
  position: sticky;
  top: 92px;
}

@media (max-width: 1160px) {
  .wrap {
    grid-template-columns: 220px minmax(0, 1fr);
  }
}

@media (max-width: 820px) {
  .left-rail {
    position: static;
  }

  .wrap,
  .wrap.nol,
  .wrap.solo {
    grid-template-columns: 1fr;
    gap: var(--s-5);
    padding: var(--s-4) var(--s-4) var(--s-7);
  }
}

@media (max-width: 600px) {
  .prev span {
    display: none;
  }
}
</style>
