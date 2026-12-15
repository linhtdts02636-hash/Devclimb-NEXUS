<script setup>
import { onBeforeUnmount, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { maintenanceApi } from '../../features/admin/maintenanceApi'

const POLL_INTERVAL_MILLISECONDS = 30000

const router = useRouter()
let pollTimer = null

// Hết bảo trì thì tự quay về trang chủ; lỗi mạng thì im lặng và hỏi lại lần sau.
async function checkMaintenance() {
  try {
    if (!(await maintenanceApi.get())) {
      router.replace('/')
    }
  } catch {
    // Bỏ qua, lần poll kế tiếp sẽ thử lại.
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
  <main class="maintenance-page">
    <section class="card" aria-labelledby="maintenance-heading">
      <span class="badge">HTTP 503</span>
      <h1 id="maintenance-heading">DevClimb is under maintenance</h1>
      <p>We are making some improvements. Please check back in a little while. This page refreshes on its own.</p>
      <button class="btn p" type="button" @click="checkMaintenance">Check again</button>
    </section>
  </main>
</template>

<style scoped>
.maintenance-page {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 100svh;
  padding: var(--s-6) var(--s-5);
  background: var(--bg);
}

.card {
  display: grid;
  gap: var(--s-4);
  justify-items: start;
  width: 100%;
  max-width: 520px;
  padding: var(--s-6);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
}

.badge {
  padding: 4px 10px;
  border: 1px solid var(--line2);
  border-radius: 999px;
  font: 500 11px/1.2 var(--f-mono);
  letter-spacing: 0.06em;
  color: var(--bad);
}

h1 {
  font: 600 22px/1.2 var(--f-head);
  letter-spacing: -0.025em;
  color: var(--tx);
}

p {
  font-size: var(--t-sm);
  line-height: 1.6;
  color: var(--tx2);
}
</style>
