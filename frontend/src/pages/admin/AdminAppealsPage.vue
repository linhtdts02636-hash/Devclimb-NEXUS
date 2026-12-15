<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import BaseModal from '../../components/common/BaseModal.vue'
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

function openAppeal(appeal) {
  selectedId.value = appeal.id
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
    selectedId.value = null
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
onMounted(load)
onBeforeUnmount(() => {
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

    <AdminInboxSplit :busy="isLoading">
      <template #empty>
        <p v-if="!isLoading && result.items.length === 0" class="empty">No appeals in this view.</p>
      </template>

      <template #rows>
        <button v-for="appeal in result.items" :key="appeal.id" type="button" class="row" @click="openAppeal(appeal)">
          <span class="row__title">
            <span class="row__label">{{ subjectLabel(appeal) }}</span>
            <span v-if="appeal.banned" class="chip chip--banned">banned</span>
            <span class="chip" :class="`chip--${appeal.status.toLowerCase()}`">{{ appeal.status.toLowerCase() }}</span>
          </span>
          <small>{{ WARN_TYPE_LABELS[appeal.warnType] }} · appealed {{ formatDate(appeal.createdAt) }}</small>
          <small class="row__note">{{ appeal.content }}</small>
        </button>
      </template>

      <template #pager>
        <nav class="pager" aria-label="Pagination">
          <button class="btn" type="button" :disabled="page === 0 || isLoading" @click="goToPage(page - 1)">Previous</button>
          <span>Page {{ page + 1 }} of {{ pageCount }} · {{ result.total }} total</span>
          <button class="btn" type="button" :disabled="page + 1 >= pageCount || isLoading" @click="goToPage(page + 1)">Next</button>
        </nav>
      </template>
    </AdminInboxSplit>

    <BaseModal :open="selected !== null" :title="selected ? subjectLabel(selected) : 'Appeal'" size="lg" @close="selectedId = null">
      <div v-if="selected" class="detail" data-test="appeal-detail">
        <p class="chips">
          <span v-if="selected.banned" class="chip chip--banned">banned</span>
          <span class="chip" :class="`chip--${selected.status.toLowerCase()}`">{{ selected.status.toLowerCase() }}</span>
        </p>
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
        <SkeletonCard v-if="isHistoryLoading" height="40px" plain label="Loading warning history" />
        <p v-else-if="history.length === 0" class="hint">No warnings on record.</p>
        <ul v-else class="history">
          <li v-for="warn in history" :key="warn.id" :class="{ 'is-current': warn.id === selected.warnId }">
            <span class="chip" :class="{ 'chip--pending': warn.active }">{{ warn.active ? 'active' : 'inactive' }}</span>
            <span>{{ WARN_TYPE_LABELS[warn.type] }}</span>
            <small>{{ formatDate(warn.startDate) }} · {{ warn.reason }}</small>
          </li>
        </ul>
        <p v-if="selected.status === 'PENDING'" class="hint">{{ approveHint(selected) }} A rejection is final.</p>
      </div>
      <template #footer>
        <template v-if="selected">
          <RouterLink class="btn" :to="subjectLink(selected)">Open {{ selected.communityName ? 'community' : 'user' }} ↗</RouterLink>
          <span class="spacer"></span>
          <template v-if="selected.status === 'PENDING'">
            <button type="button" class="btn" :disabled="isChanging" @click="decide(selected, 'REJECTED')">Reject</button>
            <button type="button" class="btn p" :disabled="isChanging" @click="decide(selected, 'APPROVED')">Approve</button>
          </template>
        </template>
      </template>
    </BaseModal>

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
  padding: var(--s-4) var(--s-5);
  text-align: left;
  background: none;
  border: 0;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.row:hover {
  background: var(--s2);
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

.detail {
  display: grid;
  gap: var(--s-4);
}

.chips {
  display: flex;
  gap: var(--s-2);
  margin: 0;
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
