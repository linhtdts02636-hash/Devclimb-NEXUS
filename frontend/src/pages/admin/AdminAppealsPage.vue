<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { describeApiError } from '../../config/apiClient'
import { adminAppealApi } from '../../features/admin/adminAppealApi'
import { adminCommunitiesApi, adminUsersApi, VIOLATION_TYPES } from '../../features/admin/adminModerationApi'
import AdminInboxSplit from '../../features/admin/components/AdminInboxSplit.vue'
import AdminLayout from '../../features/admin/components/AdminLayout.vue'
import AdminPageHeader from '../../features/admin/components/AdminPageHeader.vue'

const PAGE_SIZE = 20

const STATUS_FILTERS = [
  { value: 'PENDING', label: 'Pending' },
  { value: 'APPROVED', label: 'Approved' },
  { value: 'REJECTED', label: 'Rejected' },
  { value: 'ALL', label: 'All' },
]

const WARN_TYPE_LABELS = Object.fromEntries(VIOLATION_TYPES.map((type) => [type.value, type.label]))

const status = ref('PENDING')
const page = ref(0)
const result = ref({ items: [], page: 0, size: PAGE_SIZE, total: 0 })
const selectedId = ref(null)
const isLoading = ref(false)
const isChanging = ref(false)
// Mỗi lần tải có số thứ tự riêng: phản hồi chậm của bộ lọc cũ không được ghi đè kết quả của bộ lọc mới.
let loadSequence = 0
const errorMessage = ref('')
// Lịch sử cảnh cáo của đối tượng đang xem; tải riêng khi chọn dòng.
const history = ref([])
const isHistoryLoading = ref(false)
let historySequence = 0
const toast = ref('')
let toastTimer = null

const pageCount = computed(() => Math.max(1, Math.ceil(result.value.total / PAGE_SIZE)))
const selected = computed(() => result.value.items.find((appeal) => appeal.id === selectedId.value) ?? null)

async function load() {
  const sequence = ++loadSequence
  isLoading.value = true
  errorMessage.value = ''
  try {
    const data = await adminAppealApi.list({ status: status.value, page: page.value, size: PAGE_SIZE })
    if (sequence !== loadSequence) return
    const lastPage = Math.max(0, Math.ceil(data.total / PAGE_SIZE) - 1)
    if (page.value > lastPage) {
      page.value = lastPage
      return
    }
    result.value = data
    if (!data.items.some((appeal) => appeal.id === selectedId.value)) selectedId.value = null
  } catch (error) {
    if (sequence !== loadSequence) return
    errorMessage.value = describeApiError(error).message
  } finally {
    if (sequence === loadSequence) isLoading.value = false
  }
}

async function loadHistory(appeal) {
  const sequence = ++historySequence
  history.value = []
  if (!appeal) {
    isHistoryLoading.value = false
    return
  }
  isHistoryLoading.value = true
  try {
    const warnings = appeal.communityId
      ? await adminCommunitiesApi.warnings(appeal.communityId)
      : await adminUsersApi.warnings(appeal.appellantId)
    if (sequence === historySequence) history.value = warnings
  } catch {
    // Lịch sử chỉ để tham khảo: lỗi tải thì bỏ trống, không chặn việc duyệt.
  } finally {
    if (sequence === historySequence) isHistoryLoading.value = false
  }
}

function toggleSelected(appeal) {
  selectedId.value = appeal.id === selectedId.value ? null : appeal.id
}

// Esc đóng chi tiết, trừ khi đang gõ trong ô nhập hoặc có hộp thoại mở.
function closeOnEscape(event) {
  if (event.key !== 'Escape' || selectedId.value === null) return
  if (/input|textarea|select/i.test(event.target.tagName) || document.querySelector('dialog[open]')) return
  selectedId.value = null
}

function goToPage(next) {
  if (next < 0 || next >= pageCount.value) return
  page.value = next
  selectedId.value = null
}

async function decide(appeal, newStatus) {
  if (isChanging.value) return
  isChanging.value = true
  errorMessage.value = ''
  try {
    await adminAppealApi.changeStatus(appeal.id, newStatus)
    showToast(newStatus === 'APPROVED' ? 'Appeal approved.' : 'Appeal rejected.')
    await load()
    window.dispatchEvent(new CustomEvent('admin-appeals-changed'))
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    isChanging.value = false
  }
}

// Cảnh cáo cộng đồng có communityName; còn lại là cảnh cáo hoặc khoá tài khoản.
function subjectLabel(appeal) {
  return appeal.communityName ? `c/${appeal.communityName}` : appeal.appellantName
}

function subjectLink(appeal) {
  return appeal.communityName ? `/community/${appeal.communityName}` : `/user/${appeal.appellantId}`
}

function approveHint(appeal) {
  const subject = appeal.communityName ? 'the community' : 'the account'
  return appeal.banned
    ? `Approving lifts the ban on ${subject} and clears its warnings.`
    : 'Approving clears this warning.'
}

function formatDate(value) {
  return value ? new Date(value).toLocaleString('en-US', { dateStyle: 'medium', timeStyle: 'short' }) : ''
}

function showToast(message) {
  toast.value = message
  if (toastTimer) window.clearTimeout(toastTimer)
  toastTimer = window.setTimeout(() => {
    toast.value = ''
  }, 3000)
}

// Đổi bộ lọc thì về trang đầu; watch của page sẽ tự tải lại, còn nếu page đã là 0 thì tải ngay.
watch(status, () => {
  selectedId.value = null
  if (page.value === 0) load()
  else page.value = 0
})
watch(page, load)
watch(selectedId, () => loadHistory(selected.value))
onMounted(() => {
  load()
  window.addEventListener('keydown', closeOnEscape)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', closeOnEscape)
  if (toastTimer) window.clearTimeout(toastTimer)
})
</script>

<template>
  <AdminLayout load-counts>
    <AdminPageHeader title="Appeals" description="Warnings and bans that members asked to have reviewed. Approve to lift them, or reject to keep them." />

    <div class="toolbar">
      <div class="seg" role="group" aria-label="Status filter">
        <button v-for="option in STATUS_FILTERS" :key="option.value" type="button" :aria-pressed="status === option.value" @click="status = option.value">{{ option.label }}</button>
      </div>
    </div>

    <p v-if="errorMessage" class="error" role="alert">{{ errorMessage }}</p>

    <AdminInboxSplit :detail-open="selected !== null" :busy="isLoading">
      <template #empty>
        <p v-if="!isLoading && result.items.length === 0" class="empty">No appeals in this view.</p>
      </template>

      <template #rows>
        <button v-for="appeal in result.items" :key="appeal.id" type="button" class="row" :aria-selected="appeal.id === selectedId" @click="toggleSelected(appeal)">
          <span class="row__title">
            <span class="row__label">{{ subjectLabel(appeal) }}</span>
            <span v-if="appeal.banned" class="chip chip--banned">banned</span>
            <span class="chip" :class="`chip--${appeal.status.toLowerCase()}`">{{ appeal.status.toLowerCase() }}</span>
          </span>
          <small>{{ WARN_TYPE_LABELS[appeal.warnType] }} · appealed {{ formatDate(appeal.createdAt) }}</small>
          <small v-if="!selected" class="row__note">{{ appeal.content }}</small>
        </button>
      </template>

      <template #pager>
        <nav class="pager" aria-label="Pagination">
          <button class="btn" type="button" :disabled="page === 0 || isLoading" @click="goToPage(page - 1)">Previous</button>
          <span>Page {{ page + 1 }} of {{ pageCount }} · {{ result.total }} total</span>
          <button class="btn" type="button" :disabled="page + 1 >= pageCount || isLoading" @click="goToPage(page + 1)">Next</button>
        </nav>
      </template>

      <template #detail>
        <h2>
          {{ subjectLabel(selected) }}
          <span v-if="selected.banned" class="chip chip--banned">banned</span>
          <span class="chip" :class="`chip--${selected.status.toLowerCase()}`">{{ selected.status.toLowerCase() }}</span>
          <span class="spacer"></span>
          <button type="button" class="btn ghost" aria-label="Close appeal" @click="selectedId = null">Close <kbd>Esc</kbd></button>
        </h2>
        <dl class="facts">
          <div><dt>Type</dt><dd>{{ WARN_TYPE_LABELS[selected.warnType] }}</dd></div>
          <div><dt>Issued</dt><dd>{{ formatDate(selected.warnedAt) }}</dd></div>
          <div><dt>Appealed</dt><dd>{{ formatDate(selected.createdAt) }}</dd></div>
        </dl>
        <p class="eyebrow">Reason for the warning</p>
        <blockquote class="reason">{{ selected.warnReason }}</blockquote>
        <p class="eyebrow">{{ selected.appellantName }}'s appeal</p>
        <blockquote>{{ selected.content }}</blockquote>
        <p class="eyebrow">Warning history</p>
        <p v-if="isHistoryLoading" class="hint">Loading…</p>
        <p v-else-if="history.length === 0" class="hint">No warnings on record.</p>
        <ul v-else class="history">
          <li v-for="warn in history" :key="warn.id" :class="{ 'is-current': warn.id === selected.warnId }">
            <span class="chip" :class="{ 'chip--pending': warn.active }">{{ warn.active ? 'active' : 'inactive' }}</span>
            <span>{{ WARN_TYPE_LABELS[warn.type] }}</span>
            <small>{{ formatDate(warn.startDate) }} · {{ warn.reason }}</small>
          </li>
        </ul>
        <div class="actions">
          <RouterLink class="btn" :to="subjectLink(selected)">Open {{ selected.communityName ? 'community' : 'user' }} ↗</RouterLink>
          <template v-if="selected.status === 'PENDING'">
            <span class="spacer"></span>
            <button type="button" class="btn" :disabled="isChanging" @click="decide(selected, 'REJECTED')">Reject</button>
            <button type="button" class="btn p" :disabled="isChanging" @click="decide(selected, 'APPROVED')">Approve</button>
          </template>
        </div>
        <p v-if="selected.status === 'PENDING'" class="hint">{{ approveHint(selected) }} A rejection is final.</p>
      </template>
    </AdminInboxSplit>

    <Transition name="toast">
      <div v-if="toast" class="toast" role="status">{{ toast }}</div>
    </Transition>
  </AdminLayout>
</template>

<style scoped>
.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
  margin-bottom: var(--s-4);
}

.seg {
  display: flex;
  gap: 2px;
  padding: 2px;
  background: var(--s2);
  border-radius: var(--r-sm);
}

.seg button {
  height: 28px;
  padding: 0 var(--s-3);
  font: 500 var(--t-xs) var(--f-head);
  color: var(--tx2);
  white-space: nowrap;
  background: none;
  border: 0;
  border-radius: 6px;
  cursor: pointer;
}

.seg button[aria-pressed='true'] {
  color: var(--tx);
  background: var(--s1);
  box-shadow: 0 0 0 1px var(--line2);
}

.error {
  margin-bottom: var(--s-3);
  font-size: var(--t-sm);
  color: var(--bad);
}

.row {
  display: grid;
  gap: 2px;
  width: 100%;
  padding: var(--s-3) var(--s-4);
  text-align: left;
  background: none;
  border: 0;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.row:hover {
  background: var(--s2);
}

.row[aria-selected='true'] {
  background: var(--ac-soft);
  box-shadow: inset 2px 0 var(--ac);
}

.split--wide .row {
  padding: var(--s-4) var(--s-5);
}

.row__title {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  min-width: 0;
  font-size: var(--t-sm);
  font-weight: 500;
}

.row__label {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row small {
  overflow: hidden;
  font-size: var(--t-xs);
  color: var(--tx2);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row__note {
  color: var(--tx2);
}

.chip {
  padding: 1px var(--s-2);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  white-space: nowrap;
  background: var(--s2);
  border-radius: 999px;
}

.chip--pending {
  color: var(--warn);
  background: color-mix(in srgb, var(--warn) 14%, transparent);
}

.chip--approved {
  color: var(--ok);
  background: color-mix(in srgb, var(--ok) 14%, transparent);
}

.chip--rejected,
.chip--banned {
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 14%, transparent);
}

.empty {
  padding: var(--s-6);
  font-size: var(--t-sm);
  color: var(--tx2);
  text-align: center;
}

.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--s-3) var(--s-4);
  font-size: var(--t-sm);
  color: var(--tx2);
  border-top: 1px solid var(--line);
}

h2 {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
  align-items: center;
  font: 600 var(--t-lg) var(--f-head);
  overflow-wrap: anywhere;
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

.facts dt,
.eyebrow {
  font: 400 11px var(--f-mono);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.facts dd {
  font: 500 var(--t-md) var(--f-mono);
}

blockquote {
  padding: var(--s-4);
  font-size: var(--t-md);
  background: var(--s2);
  border-left: 2px solid var(--ac);
  border-radius: 0 var(--r-sm) var(--r-sm) 0;
  overflow-wrap: anywhere;
}

blockquote.reason {
  border-left-color: var(--bad);
}

.actions {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  align-items: center;
}

.spacer {
  flex: 1;
}

.hint {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.history {
  display: grid;
  gap: var(--s-2);
  max-height: 180px;
  margin: 0;
  padding: 0;
  overflow-y: auto;
  list-style: none;
}

.history li {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  align-items: center;
  padding: var(--s-2) var(--s-3);
  font-size: var(--t-sm);
  background: var(--s2);
  border-radius: var(--r-sm);
}

.history li.is-current {
  box-shadow: inset 2px 0 var(--ac);
}

.history small {
  flex-basis: 100%;
  color: var(--tx2);
  overflow-wrap: anywhere;
}

kbd {
  padding: 1px 6px;
  font: 400 11px var(--f-mono);
  border: 1px solid var(--line2);
  border-radius: 5px;
}

.btn.ghost {
  height: 28px;
  padding: 0 var(--s-3);
  font-size: var(--t-xs);
  color: var(--tx2);
  background: none;
}

.toast {
  position: fixed;
  right: var(--s-5);
  bottom: var(--s-5);
  z-index: 60;
  padding: var(--s-3) var(--s-4);
  font-size: var(--t-sm);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
}

.toast-enter-active,
.toast-leave-active {
  transition: opacity 0.25s var(--ease), transform 0.25s var(--ease);
}

.toast-enter-from,
.toast-leave-to {
  opacity: 0;
  transform: translateY(16px);
}

@media (max-width: 820px) {
  .facts {
    grid-template-columns: 1fr 1fr;
  }
}
</style>
