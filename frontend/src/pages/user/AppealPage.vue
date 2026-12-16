<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, onMounted, reactive, ref } from 'vue'
import { describeApiError } from '../../config/apiClient'
import { auth } from '../../config/firebase'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { VIOLATION_TYPES } from '../../features/admin/adminModerationApi'
import { setActiveWarningCount } from '../../features/appeal/activeWarnings'
import { appealApi } from '../../features/appeal/appealApi'
import BannedNavbar from '../../features/appeal/components/BannedNavbar.vue'
import { useAuthStore } from '../../stores/authStore'

const MAX_CONTENT_LENGTH = 1000
// Bản ghi khóa có ngày kết thúc xa hàng chục năm; coi như không hết hạn.
const NO_EXPIRY_YEARS = 50

const WARN_TYPE_LABELS = Object.fromEntries(VIOLATION_TYPES.map((type) => [type.value, type.label]))
const STATUS_TEXT = { PENDING: 'waiting for review', APPROVED: 'approved', REJECTED: 'rejected' }
const STATUS_HINT = { PENDING: 'An admin will review it.', APPROVED: 'This warning was lifted.', REJECTED: 'This decision is final.' }

const authStore = useAuthStore()
const warns = ref([])
const isLoading = ref(true)
const loadError = ref('')
const drafts = reactive({})
const submitting = ref(null)
const submitErrors = reactive({})

const isBanned = computed(() => authStore.status === 'banned')

// Danh sách đã sắp mới nhất trước: cảnh cáo đầu tiên của mỗi phạm vi đang bị khóa chính là bản ghi khóa, các cảnh cáo cũ hơn vẫn chỉ là cảnh cáo.
const banRecordIds = computed(() => {
  const seenScopes = new Set()
  const ids = new Set()
  for (const warn of warns.value) {
    if (seenScopes.has(warn.communityId)) continue
    seenScopes.add(warn.communityId)
    if (warn.banned) ids.add(warn.warnId)
  }
  return ids
})

async function load() {
  loadError.value = ''
  try {
    warns.value = await appealApi.listMine()
    setActiveWarningCount(warns.value.length)
    // Ban đã được gỡ (kháng cáo được duyệt) thì mở lại phiên đầy đủ thay vì giữ trang dành cho người bị khóa.
    if (isBanned.value && !warns.value.some((warn) => warn.banned && warn.communityId === null)) {
      await authStore.resolveSession().catch(() => {})
    }
  } catch (error) {
    loadError.value = describeApiError(error).message
  } finally {
    isLoading.value = false
  }
}

async function submit(warn) {
  const content = (drafts[warn.warnId] ?? '').trim()
  if (!content || submitting.value !== null) return
  submitting.value = warn.warnId
  submitErrors[warn.warnId] = ''
  try {
    await appealApi.create({ warnId: warn.warnId, content })
    delete drafts[warn.warnId]
    await load()
  } catch (error) {
    submitErrors[warn.warnId] = describeApiError(error).message
  } finally {
    submitting.value = null
  }
}

function cardTitle(warn) {
  const isBan = banRecordIds.value.has(warn.warnId)
  if (warn.communityName) return isBan ? `Community c/${warn.communityName} is banned` : `Community c/${warn.communityName}`
  return isBan ? 'Account ban' : 'Account warning'
}

function hasNoExpiry(warn) {
  const limit = new Date()
  limit.setFullYear(limit.getFullYear() + NO_EXPIRY_YEARS)
  return new Date(warn.endDate) > limit
}

function formatDate(value) {
  return new Date(value).toLocaleDateString('en-US', { dateStyle: 'medium' })
}

onMounted(load)
</script>

<template>
  <BannedNavbar v-if="isBanned" />
  <UserNavbar v-else />
  <main class="wrap">
    <h1>{{ isBanned ? 'Your account is banned' : 'Warnings' }}</h1>
    <div v-if="isBanned" class="notice"><b>Signed in as {{ auth.currentUser?.email }}</b></div>

    <p v-if="loadError" class="error" role="alert">{{ loadError }}</p>
    <SkeletonCard v-else-if="isLoading" height="120px" plain label="Loading warnings" />
    <div v-else-if="warns.length === 0" class="empty">You have no active warnings. Everything is in good standing.</div>

    <section v-for="warn in warns" :key="warn.warnId" class="card">
      <h2>
        {{ cardTitle(warn) }}
        <span class="chip" :class="banRecordIds.has(warn.warnId) ? 'chip--bad' : 'chip--warn'">{{ banRecordIds.has(warn.warnId) ? 'banned' : 'warned' }}</span>
        <span class="chip">{{ WARN_TYPE_LABELS[warn.type] }}</span>
      </h2>
      <dl class="facts">
        <div><dt>Issued</dt><dd>{{ formatDate(warn.startDate) }}</dd></div>
        <div><dt>Expires</dt><dd>{{ hasNoExpiry(warn) ? 'no expiry' : formatDate(warn.endDate) }}</dd></div>
        <div><dt>Scope</dt><dd>{{ warn.communityName ? `c/${warn.communityName}` : 'Whole account' }}</dd></div>
      </dl>
      <div>
        <p class="label">Reason from the admin</p>
        <blockquote class="reason">{{ warn.reason }}</blockquote>
      </div>

      <div v-if="warn.appealStatus" class="sent">
        <p class="label">Your appeal</p>
        <blockquote>{{ warn.appealContent }}</blockquote>
        <div class="row">
          <span class="chip" :class="`chip--${warn.appealStatus.toLowerCase()}`">{{ STATUS_TEXT[warn.appealStatus] }}</span>
          <span class="hint">{{ STATUS_HINT[warn.appealStatus] }}</span>
        </div>
      </div>

      <form v-else-if="warn.canAppeal" class="form" @submit.prevent="submit(warn)">
        <label :for="`appeal-${warn.warnId}`">{{ banRecordIds.has(warn.warnId) ? 'Your appeal' : 'Appeal this warning' }}</label>
        <textarea
          :id="`appeal-${warn.warnId}`"
          v-model="drafts[warn.warnId]"
          :maxlength="MAX_CONTENT_LENGTH"
          placeholder="Explain what happened and why this decision should be lifted"
        ></textarea>
        <p v-if="submitErrors[warn.warnId]" class="error" role="alert">{{ submitErrors[warn.warnId] }}</p>
        <div class="row">
          <span class="count">{{ (drafts[warn.warnId] ?? '').length }} / {{ MAX_CONTENT_LENGTH }}</span>
          <button class="btn p" type="submit" :disabled="!(drafts[warn.warnId] ?? '').trim() || submitting !== null">
            {{ submitting === warn.warnId ? 'Sending…' : 'Send appeal' }}
          </button>
        </div>
        <p class="hint">One appeal per warning. A rejected appeal is final.</p>
      </form>
    </section>
  </main>
</template>

<style scoped>
.wrap {
  display: grid;
  gap: var(--s-5);
  max-width: 720px;
  margin: 0 auto;
  padding: var(--s-6) var(--s-5) 96px;
}

h1 {
  font: 600 26px / 1.2 var(--f-head);
  letter-spacing: -0.025em;
}

.notice {
  padding: var(--s-4) var(--s-5);
  background: color-mix(in srgb, var(--bad) 8%, var(--s1));
  border: 1px solid color-mix(in srgb, var(--bad) 40%, transparent);
  border-radius: var(--r);
}

.notice b {
  font-weight: 600;
}

.card {
  display: grid;
  gap: var(--s-4);
  padding: var(--s-5);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.card h2 {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
  align-items: center;
  font: 600 var(--t-lg) var(--f-head);
}

.facts,
.facts dd,
.facts dt,
blockquote {
  margin: 0;
}

.facts {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: var(--s-3);
}

.facts dd {
  font: 500 var(--t-md) var(--f-head);
}

.facts dt,
.label {
  font: 400 11px var(--f-head);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

blockquote {
  margin-top: var(--s-1);
  padding: var(--s-4);
  background: var(--s2);
  border-left: 2px solid var(--ac);
  border-radius: 0 var(--r-sm) var(--r-sm) 0;
  overflow-wrap: anywhere;
}

blockquote.reason {
  border-left-color: var(--bad);
}

.sent,
.form {
  display: grid;
  gap: var(--s-2);
}

label {
  font-size: var(--t-sm);
  font-weight: 500;
}

textarea {
  width: 100%;
  min-height: 110px;
  padding: var(--s-3);
  font: inherit;
  font-size: var(--t-sm);
  color: inherit;
  background: var(--bg);
  border: 1px solid var(--line2);
  border-radius: 10px;
  outline: none;
  resize: vertical;
}

textarea:focus {
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.row {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
  align-items: center;
  justify-content: space-between;
}

.count,
.hint {
  font-size: var(--t-xs);
  color: var(--tx2);
}

.count {
  font-family: var(--f-head);
}

.chip {
  padding: 1px var(--s-2);
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
  white-space: nowrap;
  background: var(--s2);
  border-radius: 999px;
}

.chip--bad,
.chip--rejected {
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 14%, transparent);
}

.chip--warn,
.chip--pending {
  color: var(--warn);
  background: color-mix(in srgb, var(--warn) 14%, transparent);
}

.chip--approved {
  color: var(--ok);
  background: color-mix(in srgb, var(--ok) 14%, transparent);
}

.empty {
  padding: var(--s-6);
  color: var(--tx2);
  text-align: center;
  border: 1px dashed var(--line2);
  border-radius: var(--r);
}

.muted {
  color: var(--tx2);
}

.error {
  font-size: var(--t-sm);
  color: var(--bad);
}

@media (max-width: 640px) {
  .wrap {
    padding: var(--s-4) var(--s-4) 80px;
  }

  .facts {
    grid-template-columns: 1fr;
  }
}
</style>
