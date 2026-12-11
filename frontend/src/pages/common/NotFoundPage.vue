<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import SiteFooter from '../../components/layouts/SiteFooter.vue'
import GuestNavbar from '../../components/layouts/guest/GuestNavbar.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { useAuthStore } from '../../stores/authStore'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const copied = ref(false)
let copyTimer = null

const isAuthenticated = computed(() => authStore.status === 'authenticated')
const homeDestination = computed(() => (isAuthenticated.value ? '/puzzles' : '/'))
const requestedPath = computed(() => route.fullPath || '/')

async function copyTrace() {
  const trace = `path: "${requestedPath.value}"\nstatus: 404 NOT_FOUND`
  try {
    await navigator.clipboard?.writeText(trace)
    copied.value = true
    if (copyTimer) window.clearTimeout(copyTimer)
    copyTimer = window.setTimeout(() => {
      copied.value = false
    }, 1600)
  } catch {
    // Bỏ qua nếu trình duyệt chặn quyền clipboard.
  }
}

function goBack() {
  if (window.history.length > 1) {
    router.back()
    return
  }
  router.push(homeDestination.value)
}

// Cho phép bấm phím H để quay về trang chính khi không đang nhập liệu.
function handleKeydown(event) {
  const tag = event.target?.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || event.target?.isContentEditable) return
  if (event.metaKey || event.ctrlKey || event.altKey) return
  if (event.key === 'h' || event.key === 'H') {
    event.preventDefault()
    router.push(homeDestination.value)
  }
}

onMounted(() => {
  authStore.initialize()
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
  if (copyTimer) window.clearTimeout(copyTimer)
})
</script>

<template>
  <div class="not-found-page">
    <UserNavbar v-if="isAuthenticated" />
    <GuestNavbar v-else />

    <main class="stage">
      <span class="plus left" aria-hidden="true">+</span>
      <span class="plus right" aria-hidden="true">+</span>

      <div class="canvas">
        <div class="status-row">
          <div class="nf-badge">
            <span class="dot-bad" aria-hidden="true"></span>
            <span class="nf-badge-code">HTTP 404</span>
            <span>/</span>
            <span>Route not found</span>
          </div>
        </div>

        <section class="nf-card" aria-labelledby="nf-title">
          <div class="nf-card-head">
            <span class="code-404">404</span>
            <div class="head-sep" aria-hidden="true"></div>
            <div class="head-copy">
              <span class="mono-meta">Navigation status</span>
              <h1 id="nf-title">Page Not Found</h1>
            </div>
          </div>

          <p class="lead">
            The page you asked for does not exist or may have moved. Return home or browse puzzles instead.
          </p>

          <div class="trace-box">
            <div class="trace-head">
              <span>Diagnostic trace</span>
              <button
                class="trace-copy"
                type="button"
                :aria-label="copied ? 'Trace copied' : 'Copy trace'"
                @click="copyTrace"
              >
                <svg v-if="copied" class="ic ok" viewBox="0 0 24 24" aria-hidden="true">
                  <polyline points="20 6 9 17 4 12" />
                </svg>
                <svg v-else class="ic" viewBox="0 0 24 24" aria-hidden="true">
                  <rect width="14" height="14" x="8" y="8" rx="2" />
                  <path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2" />
                </svg>
              </button>
            </div>
            <pre class="trace-pre"><span class="ln">01</span>  <span class="k">path</span>    : <span class="err">"{{ requestedPath }}"</span>
<span class="ln">02</span>  <span class="k">status</span>  : <span class="err">404 NOT_FOUND</span>
<span class="ln">03</span>  <span class="k">gateway</span> : <span class="ok">healthy</span></pre>
          </div>

          <div class="actions">
            <RouterLink class="btn p" to="/">
              <span>Go Home</span>
              <kbd class="kbd">H</kbd>
            </RouterLink>
            <RouterLink class="btn" to="/puzzles">Browse Puzzles</RouterLink>
            <button class="btn ghost" type="button" @click="goBack">Go Back</button>
          </div>
        </section>

        <div class="foot-hints">
        </div>
      </div>
    </main>

    <SiteFooter />
  </div>
</template>

<style scoped>
.not-found-page {
  min-height: 100svh;
  display: flex;
  flex-direction: column;
  background: var(--bg);
}

.stage {
  position: relative;
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  max-width: var(--rail);
  margin: 0 auto;
  padding: var(--s-6) var(--s-5);
  border-inline: 1px solid var(--line);
}

.plus {
  position: absolute;
  top: -8px;
  padding: 1px 2px;
  background: var(--bg);
  font: 400 14px/1 var(--f-mono);
  color: var(--tx3);
  user-select: none;
}

.plus.left {
  left: -6px;
}

.plus.right {
  right: -6px;
}

.canvas {
  display: flex;
  flex-direction: column;
  gap: var(--s-4);
  width: 100%;
  max-width: 720px;
}

.status-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
}

.nf-badge {
  display: inline-flex;
  align-items: center;
  gap: var(--s-2);
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--s1);
  border: 1px solid var(--line2);
  font: 500 11px/1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.nf-badge-code {
  color: var(--bad);
}

.dot-bad {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--bad);
}

.mono-meta {
  font: 400 11px/1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.nf-card {
  display: flex;
  flex-direction: column;
  gap: var(--s-5);
  padding: var(--s-6);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
}

.nf-card-head {
  display: flex;
  align-items: center;
  gap: var(--s-4);
  padding-bottom: var(--s-4);
  border-bottom: 1px solid var(--line);
}

.code-404 {
  font: 500 44px/1 var(--f-mono);
  letter-spacing: -0.03em;
  font-variant-numeric: tabular-nums;
  color: var(--tx);
}

.head-sep {
  width: 1px;
  height: 36px;
  background: var(--line2);
}

.head-copy {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.head-copy h1 {
  margin: 0;
  font: 600 20px/1.2 var(--f-head);
  letter-spacing: -0.025em;
}

.lead {
  margin: 0;
  color: var(--tx2);
  font-size: var(--t-sm);
  line-height: 1.6;
}

.trace-box {
  padding: var(--s-4);
  border-radius: var(--r);
  background: var(--editor-bg);
  border: 1px solid var(--line2);
  color: var(--editor-tx);
  font: 400 12px/1.65 var(--f-mono);
  overflow-x: auto;
}

.trace-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
  padding-bottom: var(--s-2);
  margin-bottom: var(--s-3);
  border-bottom: 1px solid var(--line);
  color: var(--editor-syn-c);
  font-size: 11px;
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.trace-copy {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 8px;
  border-radius: 6px;
  background: var(--s2);
  border: 1px solid var(--line2);
  color: var(--editor-tx);
  font: 500 11px/1.2 var(--f-mono);
  transition: background 0.15s var(--ease);
}

.trace-copy:hover {
  background: var(--s3);
}

.ic {
  width: 12px;
  height: 12px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.ic.ok {
  color: var(--ok);
}

.trace-pre {
  margin: 0;
  font: inherit;
}

.ln {
  color: var(--editor-syn-c);
  opacity: 0.65;
  user-select: none;
}

.k {
  color: var(--editor-syn-k);
}

.err {
  color: var(--bad);
}

.ok {
  color: var(--ok);
}

.actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--s-2);
}

.btn.ghost {
  background: transparent;
  color: var(--tx2);
}

.btn.ghost:hover {
  background: var(--s2);
  color: var(--tx);
}

.kbd {
  padding: 2px 5px;
  border-radius: 5px;
  background: var(--s2);
  border: 1px solid var(--line2);
  color: var(--tx);
  font: 500 10px/1 var(--f-mono);
}

.btn.p .kbd {
  background: rgba(0, 0, 0, 0.18);
  border-color: transparent;
  color: var(--ac-ink);
}

.foot-hints {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding: 0 var(--s-1);
}

.shortcut-hint {
  display: flex;
  align-items: center;
  gap: 6px;
}

@media (max-width: 600px) {
  .nf-card {
    padding: var(--s-5);
  }

  .code-404 {
    font-size: 34px;
  }
}
</style>
