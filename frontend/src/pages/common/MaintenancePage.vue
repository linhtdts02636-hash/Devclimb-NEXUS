<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import CellGridBackdrop from '../../components/common/CellGridBackdrop.vue'
import ThemeToggle from '../../components/common/ThemeToggle.vue'
import { maintenanceApi } from '../../features/admin/maintenanceApi'
import { rememberMaintenanceStatus } from '../../router/guards/maintenanceGuard'

const POLL_INTERVAL_MILLISECONDS = 30000

const router = useRouter()
const isChecking = ref(false)
const lastCheckedAt = ref(null)
const contentElement = ref(null)
let pollTimer = null

function formatTime(date) {
  return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })
}

// Hết bảo trì thì tự quay về trang chủ; lỗi mạng thì im lặng và hỏi lại lần sau.
async function checkMaintenance() {
  if (isChecking.value) return
  isChecking.value = true
  try {
    const enabled = await maintenanceApi.get()
    lastCheckedAt.value = new Date()
    // Cập nhật cache của router guard, nếu không guard còn nhớ "đang bảo trì" và đẩy người dùng ngược về đây.
    rememberMaintenanceStatus(enabled)
    if (!enabled) router.replace('/')
  } catch {
    // Bỏ qua, lần poll kế tiếp sẽ thử lại.
  } finally {
    isChecking.value = false
  }
}

onMounted(() => {
  checkMaintenance()
  pollTimer = window.setInterval(checkMaintenance, POLL_INTERVAL_MILLISECONDS)
})

onBeforeUnmount(() => {
  if (pollTimer) window.clearInterval(pollTimer)
})
</script>

<template>
  <div class="maintenance-page">
    <CellGridBackdrop :avoid="contentElement" />

    <header class="top-bar">
      <span class="brand">
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M3 20 10 7l4 7 3-4 4 10z" /></svg>
        <span>DevClimb</span>
      </span>
      <ThemeToggle />
    </header>

    <main ref="contentElement" class="content">
      <span class="eyebrow reveal" style="--reveal-index: 0">
        <svg class="gear" viewBox="0 0 24 24" aria-hidden="true">
          <path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z" />
          <circle cx="12" cy="12" r="3" />
        </svg>
        Maintenance in progress
      </span>

      <h1 class="reveal" style="--reveal-index: 1">We'll be right back</h1>
      <p class="lead reveal" style="--reveal-index: 2">
        DevClimb is getting an update. Your puzzles, communities and progress are safe.
        This page refreshes by itself as soon as we are back.
      </p>

      <div class="panel reveal" style="--reveal-index: 3">
        <div class="status" role="status" aria-live="polite">
          <span class="pulse-dot" aria-hidden="true" />
          <span>Checking every 30 seconds</span>
          <span v-if="lastCheckedAt" class="last-checked">Last checked {{ formatTime(lastCheckedAt) }}</span>
        </div>
        <button class="btn p check-button" type="button" :disabled="isChecking" @click="checkMaintenance">
          {{ isChecking ? 'Checking…' : 'Check again' }}
        </button>
      </div>
    </main>

    <footer class="bottom-bar">
      <RouterLink class="admin-link" to="/login">Admin sign in</RouterLink>
    </footer>
  </div>
</template>

<style scoped>
.maintenance-page {
  position: relative;
  display: grid;
  grid-template-rows: auto 1fr auto;
  min-height: 100svh;
  overflow: hidden;
  background: var(--bg);
  isolation: isolate;
}

/* Quầng sáng nằm sau tiêu đề; lưới ô ở CellGridBackdrop bị mờ về tâm nên vùng chữ luôn yên tĩnh. */
.maintenance-page::after {
  content: '';
  position: absolute;
  inset: 0;
  z-index: -1;
  pointer-events: none;
  background: radial-gradient(ellipse 44% 30% at 50% 46%, var(--ac-soft), transparent 72%);
  animation: glow-breathe 9s ease-in-out infinite alternate;
}

.top-bar,
.bottom-bar {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  padding: var(--s-4) var(--s-5);
}

.top-bar {
  justify-content: space-between;
}

.bottom-bar {
  justify-content: center;
}

.brand {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  font: 600 var(--t-lg) var(--f-head);
  letter-spacing: -0.02em;
  color: var(--tx);
}

.brand svg {
  width: 22px;
  height: 22px;
  fill: none;
  stroke: var(--ac);
  stroke-width: 2.2;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.content {
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: var(--s-5);
  width: 100%;
  max-width: 720px;
  margin: 0 auto;
  padding: var(--s-6) var(--s-5);
  text-align: center;
}

.eyebrow {
  display: inline-flex;
  align-items: center;
  gap: var(--s-2);
  padding: 6px 14px 6px 10px;
  background: var(--ac-soft);
  border: 1px solid color-mix(in srgb, var(--ac) 30%, transparent);
  border-radius: 999px;
  font: 500 var(--t-sm) / 1.2 var(--f-body);
  color: var(--ac);
}

.gear {
  width: 18px;
  height: 18px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
  animation: gear-turn 18s linear infinite;
}

h1 {
  font: 600 clamp(44px, 6.4vw, 76px) / 1.02 var(--f-head);
  letter-spacing: -0.04em;
  color: var(--tx);
}

.lead {
  max-width: 50ch;
  text-wrap: balance;
  font-size: clamp(16px, 1.35vw, 19px);
  line-height: 1.65;
  color: var(--tx2);
}

/* Thẻ kính: nền bán trong suốt để quầng sáng phía sau vẫn lấp ló. */
.panel {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: var(--s-4) var(--s-5);
  margin-top: var(--s-2);
  padding: var(--s-3) var(--s-3) var(--s-3) var(--s-5);
  background: color-mix(in srgb, var(--s1) 72%, transparent);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
  box-shadow: var(--sh-card);
  backdrop-filter: blur(14px);
}

.status {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: var(--s-1) var(--s-3);
  font: 400 var(--t-sm) / 1.4 var(--f-head);
  color: var(--tx2);
}

.last-checked {
  color: var(--tx2);
  opacity: 0.85;
}

.pulse-dot {
  width: 8px;
  height: 8px;
  background: var(--warn);
  border-radius: 50%;
  animation: pulse 2s ease-in-out infinite;
}

.check-button {
  min-height: 46px;
  padding: 0 var(--s-6);
  font-size: var(--t-md);
  transition: transform 0.2s var(--ease), background-color 0.15s var(--ease);
}

.check-button:hover:not(:disabled) {
  transform: translateY(-2px);
}

.admin-link {
  font-size: var(--t-sm);
  color: var(--tx2);
  border-radius: var(--r-sm);
  transition: color 0.15s var(--ease);
}

.admin-link:hover {
  color: var(--tx);
  text-decoration: underline;
}

.admin-link:focus-visible,
.btn:focus-visible {
  outline: 2px solid var(--ac);
  outline-offset: 3px;
}

.reveal {
  animation: reveal-up 0.5s var(--ease) both;
  animation-delay: calc(var(--reveal-index) * 80ms);
}

@keyframes reveal-up {
  from {
    opacity: 0;
    transform: translateY(12px);
  }
}

@keyframes glow-breathe {
  to {
    opacity: 0.65;
    transform: scale(1.05);
  }
}

@keyframes gear-turn {
  to {
    transform: rotate(360deg);
  }
}

@keyframes pulse {
  50% {
    opacity: 0.35;
    transform: scale(0.8);
  }
}

@media (prefers-reduced-motion: reduce) {
  .gear,
  .pulse-dot,
  .reveal,
  .maintenance-page::after {
    animation: none;
  }

  .check-button {
    transition: none;
  }

  .check-button:hover:not(:disabled) {
    transform: none;
  }
}

@media (max-width: 480px) {
  .top-bar,
  .bottom-bar {
    padding: var(--s-4);
  }

  .content {
    padding: var(--s-5) var(--s-4);
  }

  .panel {
    flex-direction: column;
    width: 100%;
    padding: var(--s-4);
  }

  .check-button {
    width: 100%;
  }
}
</style>
