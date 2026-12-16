<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import BaseModal from '../../components/common/BaseModal.vue'
import { describeApiError } from '../../config/apiClient'
import { adminReportApi } from '../../features/admin/adminReportApi'
import { VIOLATION_TYPES } from '../../features/admin/adminModerationApi'
import AdminInboxSplit from '../../features/admin/components/AdminInboxSplit.vue'
import AdminLayout from '../../features/admin/components/AdminLayout.vue'
import AdminPageHeader from '../../features/admin/components/AdminPageHeader.vue'

const PAGE_SIZE = 20

const STATUS_FILTERS = [
  { value: 'PENDING', label: 'Pending' },
  { value: 'RESOLVED', label: 'Resolved' },
  { value: 'DISMISSED', label: 'Dismissed' },
  { value: 'ALL', label: 'All' },
]

const TARGET_FILTERS = [
  { value: 'ALL', label: 'All targets' },
  { value: 'POST', label: 'Posts' },
  { value: 'COMMUNITY', label: 'Communities' },
  { value: 'USER', label: 'Users' },
]

const TARGET_NAMES = { POST: 'Post', COMMUNITY: 'Community', USER: 'User' }
const REASON_LABELS = Object.fromEntries(VIOLATION_TYPES.map((type) => [type.value, type.label]))

const status = ref('PENDING')
const targetType = ref('ALL')
const page = ref(0)
const result = ref({ items: [], page: 0, size: PAGE_SIZE, total: 0 })
const selectedId = ref(null)
const isLoading = ref(false)
const isChanging = ref(false)
// Mỗi lần tải có số thứ tự riêng: phản hồi chậm của bộ lọc cũ không được ghi đè kết quả của bộ lọc mới.
let loadSequence = 0
const errorMessage = ref('')
const toast = ref('')
let toastTimer = null

const pageCount = computed(() => Math.max(1, Math.ceil(result.value.total / PAGE_SIZE)))
const selected = computed(() => result.value.items.find((report) => report.id === selectedId.value) ?? null)

async function load() {
  const sequence = ++loadSequence
  isLoading.value = true
  errorMessage.value = ''
  try {
    const data = await adminReportApi.list({ status: status.value, targetType: targetType.value, page: page.value, size: PAGE_SIZE })
    if (sequence !== loadSequence) return
    const lastPage = Math.max(0, Math.ceil(data.total / PAGE_SIZE) - 1)
    if (page.value > lastPage) {
      page.value = lastPage
      return
    }
    result.value = data
    if (!data.items.some((report) => report.id === selectedId.value)) selectedId.value = null
  } catch (error) {
    if (sequence !== loadSequence) return
    errorMessage.value = describeApiError(error).message
  } finally {
    if (sequence === loadSequence) isLoading.value = false
  }
}

function openReport(report) {
  selectedId.value = report.id
}

function goToPage(next) {
  if (next < 0 || next >= pageCount.value) return
  page.value = next
  selectedId.value = null
}

async function close(report, newStatus) {
  if (isChanging.value) return
  isChanging.value = true
  errorMessage.value = ''
  try {
    await adminReportApi.changeStatus(report.id, newStatus)
    showToast(newStatus === 'RESOLVED' ? 'Marked as resolved.' : 'Report dismissed.')
    selectedId.value = null
    await load()
    window.dispatchEvent(new CustomEvent('admin-reports-changed'))
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    isChanging.value = false
  }
}

// Đối tượng đã bị xoá thì không còn id để dựng link.
function targetLink(report) {
  if (report.targetType === 'POST' && report.postId && report.communityName) {
    return `/community/${report.communityName}/posts/${report.postId}`
  }
  if (report.targetType === 'COMMUNITY' && report.communityName) return `/community/${report.communityName}`
  if (report.targetType === 'USER' && report.targetUserId) return `/user/${report.targetUserId}`
  return null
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
watch([status, targetType], () => {
  selectedId.value = null
  if (page.value === 0) load()
  else page.value = 0
})
watch(page, load)
onMounted(load)
onBeforeUnmount(() => {
  if (toastTimer) window.clearTimeout(toastTimer)
})
</script>

<template>
  <AdminLayout load-counts>
    <AdminPageHeader title="Reports" description="Content and accounts reported by members. Review them, then mark as resolved or dismissed." />

    <div class="toolbar">
      <div class="seg" role="group" aria-label="Status filter">
        <button v-for="option in STATUS_FILTERS" :key="option.value" type="button" :aria-pressed="status === option.value" @click="status = option.value">{{ option.label }}</button>
      </div>
      <div class="seg" role="group" aria-label="Target filter">
        <button v-for="option in TARGET_FILTERS" :key="option.value" type="button" :aria-pressed="targetType === option.value" @click="targetType = option.value">{{ option.label }}</button>
      </div>
    </div>

    <p v-if="errorMessage" class="error" role="alert">{{ errorMessage }}</p>

    <AdminInboxSplit :busy="isLoading">
      <template #empty>
        <p v-if="!isLoading && result.items.length === 0" class="empty">No reports in this view.</p>
      </template>

      <template #rows>
        <button v-for="report in result.items" :key="report.id" type="button" class="row" @click="openReport(report)">
          <span class="row__title">
            <span class="chip">{{ TARGET_NAMES[report.targetType] }}</span>
            <span class="row__label">{{ report.targetLabel }}</span>
            <span class="chip" :class="`chip--${report.status.toLowerCase()}`">{{ report.status.toLowerCase() }}</span>
          </span>
          <small>{{ REASON_LABELS[report.type] }} · by {{ report.reporterName }} · {{ formatDate(report.createdAt) }}</small>
          <small v-if="report.description" class="row__note">{{ report.description }}</small>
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

    <BaseModal :open="selected !== null" :title="selected ? selected.targetLabel : 'Report'" size="lg" @close="selectedId = null">
      <div v-if="selected" class="detail" data-test="report-detail">
        <p class="chips">
          <span class="chip">{{ TARGET_NAMES[selected.targetType] }}</span>
          <span class="chip" :class="`chip--${selected.status.toLowerCase()}`">{{ selected.status.toLowerCase() }}</span>
        </p>
        <dl class="facts">
          <div><dt>Reason</dt><dd>{{ REASON_LABELS[selected.type] }}</dd></div>
          <div><dt>Reported by</dt><dd>{{ selected.reporterName }}</dd></div>
          <div><dt>When</dt><dd>{{ formatDate(selected.createdAt) }}</dd></div>
        </dl>
        <p class="eyebrow">Reporter's note</p>
        <blockquote v-if="selected.description">{{ selected.description }}</blockquote>
        <blockquote v-else class="none">No description given.</blockquote>
        <p v-if="selected.status === 'PENDING'" class="hint">Warn or ban stays in Users and Communities: open the target, then act there.</p>
      </div>
      <template #footer>
        <template v-if="selected">
          <RouterLink v-if="targetLink(selected)" class="btn" :to="targetLink(selected)">Open {{ TARGET_NAMES[selected.targetType].toLowerCase() }} ↗</RouterLink>
          <span v-else class="chip">Target no longer exists</span>
          <span class="spacer"></span>
          <template v-if="selected.status === 'PENDING'">
            <button type="button" class="btn" :disabled="isChanging" @click="close(selected, 'DISMISSED')">Dismiss</button>
            <button type="button" class="btn p" :disabled="isChanging" @click="close(selected, 'RESOLVED')">Mark resolved</button>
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
  justify-content: space-between;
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

.row__note {
  color: var(--tx2);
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

.chip {
  padding: 1px var(--s-2);
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
  white-space: nowrap;
  background: var(--s2);
  border-radius: 999px;
}

.chip--pending {
  color: var(--warn);
  background: color-mix(in srgb, var(--warn) 14%, transparent);
}

.chip--resolved {
  color: var(--ok);
  background: color-mix(in srgb, var(--ok) 14%, transparent);
}

.empty {
  padding: var(--s-6);
  font-size: var(--t-sm);
  color: var(--tx2);
  text-align: center;
}

.pager {
  border-top: 1px solid var(--line);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--s-3) var(--s-4);
  font-size: var(--t-sm);
  color: var(--tx2);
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
  font: 400 11px var(--f-head);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.facts dd {
  font: 500 var(--t-md) var(--f-head);
}

blockquote {
  padding: var(--s-4);
  font-size: var(--t-md);
  background: var(--s2);
  border-left: 2px solid var(--ac);
  border-radius: 0 var(--r-sm) var(--r-sm) 0;
  overflow-wrap: anywhere;
}

blockquote.none {
  color: var(--tx2);
  border-left-color: var(--line2);
}

.spacer {
  flex: 1;
}

.hint {
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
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
