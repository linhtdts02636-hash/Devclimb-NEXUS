<script setup>
import SkeletonCard from '../../../components/common/SkeletonCard.vue'
import { computed, onMounted, ref, watch } from 'vue'
import Avatar from '../../../components/common/Avatar.vue'
import { describeApiError } from '../../../config/apiClient'
import { useAuthStore } from '../../../stores/authStore'
import { adminCommunitiesApi, adminUsersApi } from '../adminModerationApi'
import AdminPageHeader from './AdminPageHeader.vue'
import ModerationActionDialog from './ModerationActionDialog.vue'
import RowActionMenu from './RowActionMenu.vue'

// Một danh sách dùng cho cả Users và Communities; chỉ khác API, cột và nhãn.
const props = defineProps({
  kind: { type: String, required: true, validator: (value) => ['user', 'community'].includes(value) },
})

const emit = defineEmits(['total'])

const PAGE_SIZE = 20
const SEARCH_DEBOUNCE_MS = 300

const authStore = useAuthStore()

const isUser = computed(() => props.kind === 'user')

// Backend từ chối xử lý admin và chính mình (CANNOT_MODERATE_ADMIN / CANNOT_MODERATE_SELF), nên không hiện nút.
function canModerate(item) {
  return !isUser.value || (!item.admin && item.id !== authStore.profile?.id)
}

// Các hành động gộp vào menu ba chấm của từng hàng để bảng không phải cuộn ngang.
function actionItems(item) {
  const items = [
    { key: 'warn', label: 'Warn', disabled: !item.active },
    item.active ? { key: 'ban', label: 'Ban' } : { key: 'restore', label: 'Restore' },
  ]
  if (!isUser.value) items.push({ key: 'delete', label: 'Delete', danger: true })
  return items
}

function runRowAction(item, key) {
  if (key === 'restore') unban(item)
  else openDialog(item, key)
}

const api = computed(() => (isUser.value ? adminUsersApi : adminCommunitiesApi))
const heading = computed(() => ({
  title: isUser.value ? 'Users' : 'Communities',
  description: isUser.value
    ? 'Search accounts, warn them, ban or restore access.'
    : 'Search communities, warn them, ban, restore or delete.',
}))

const query = ref('')
const status = ref('all')
const page = ref(0)
const result = ref({ items: [], page: 0, size: PAGE_SIZE, total: 0 })
const isLoading = ref(true)
const errorMessage = ref('')
const notice = ref('')
// Tăng mỗi lần tải để bỏ qua response của request cũ.
let requestId = 0
let searchTimer = null

const dialog = ref({ target: null, mode: 'warn' })
const pageCount = computed(() => Math.max(1, Math.ceil(result.value.total / PAGE_SIZE)))

async function load() {
  const token = ++requestId
  isLoading.value = true
  errorMessage.value = ''
  try {
    const data = await api.value.list({ query: query.value.trim(), status: status.value, page: page.value, size: PAGE_SIZE })
    if (token !== requestId) return
    // Xoá/ban hàng cuối của trang cuối làm số trang giảm; lùi về trang cuối còn dữ liệu thay vì hiện trang trống.
    const lastPage = Math.max(0, Math.ceil(data.total / PAGE_SIZE) - 1)
    if (page.value > lastPage) {
      page.value = lastPage
      return load()
    }
    result.value = data
    emit('total', data.total)
  } catch (error) {
    if (token !== requestId) return
    errorMessage.value = describeApiError(error).message
  } finally {
    if (token === requestId) isLoading.value = false
  }
}

// Đổi từ khoá hoặc bộ lọc thì quay về trang đầu; gõ phím được debounce để không gọi API mỗi ký tự.
watch(query, () => {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    page.value = 0
    load()
  }, SEARCH_DEBOUNCE_MS)
})
watch(status, () => {
  page.value = 0
  load()
})

function goToPage(next) {
  if (next < 0 || next >= pageCount.value) return
  page.value = next
  load()
}

function openDialog(item, mode) {
  notice.value = ''
  dialog.value = { target: { id: item.id, name: item.name }, mode }
}

function closeDialog() {
  dialog.value = { ...dialog.value, target: null }
}

// Hộp thoại gọi hàm này; lỗi được ném lại để hộp thoại tự hiển thị.
async function runAction(target, form) {
  const { mode } = dialog.value
  if (mode === 'warn') {
    return api.value.warn(target.id, { type: form.type, content: form.reason, durationDays: form.durationDays })
  }
  if (mode === 'ban') return api.value.ban(target.id, { type: form.type, reason: form.reason })
  return api.value.remove(target.id, form.confirmName)
}

function onActionDone(actionResult) {
  const { mode, target } = dialog.value
  if (mode === 'warn') {
    notice.value = actionResult?.banned
      ? `${target.name} was banned: ${actionResult.activeWarns} warnings, limit ${actionResult.maxWarns}.`
      : `${target.name} warned (${actionResult.activeWarns} of ${actionResult.maxWarns} allowed).`
  } else if (mode === 'ban') {
    notice.value = `${target.name} was banned.`
  } else {
    notice.value = `${target.name} was deleted.`
  }
  load()
}

async function unban(item) {
  notice.value = ''
  errorMessage.value = ''
  try {
    await api.value.unban(item.id)
    notice.value = `${item.name} was restored.`
    await load()
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  }
}

function formatDate(value) {
  return value ? new Date(value).toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' }) : '—'
}

onMounted(load)
</script>

<template>
  <AdminPageHeader :title="heading.title" :description="heading.description" />

  <form class="toolbar" role="search" @submit.prevent="load">
    <input
      v-model="query"
      type="search"
      :aria-label="`Search ${heading.title.toLowerCase()}`"
      :placeholder="isUser ? 'Search by name or email' : 'Search by name'"
    />
    <select v-model="status" class="select-field" aria-label="Status filter">
      <option value="all">All</option>
      <option value="active">Active</option>
      <option value="banned">Banned</option>
    </select>
  </form>

  <p v-if="notice" class="notice" role="status">{{ notice }}</p>
  <p v-if="errorMessage" class="notice error" role="alert">
    {{ errorMessage }} <button class="btn" type="button" @click="load">Retry</button>
  </p>

  <div class="table-wrap">
    <table class="table">
      <thead>
        <tr>
          <th scope="col">{{ isUser ? 'User' : 'Community' }}</th>
          <th v-if="isUser" scope="col">Email</th>
          <th v-else scope="col">Owner</th>
          <th v-if="!isUser" scope="col">Members</th>
          <th scope="col">Warns</th>
          <th scope="col">Status</th>
          <th scope="col">Created</th>
          <th scope="col"><span class="sr-only">Actions</span></th>
        </tr>
      </thead>
      <tbody>
        <tr v-if="isLoading && !result.items.length">
          <td :colspan="isUser ? 6 : 7" class="loading-cell">
            <div class="loading-rows">
              <SkeletonCard v-for="placeholder in 4" :key="placeholder" height="36px" plain :label="placeholder === 1 ? 'Loading list' : ''" />
            </div>
          </td>
        </tr>
        <tr v-else-if="!result.items.length">
          <td :colspan="isUser ? 6 : 7" class="empty">Nothing matches.</td>
        </tr>
        <tr v-for="item in result.items" :key="item.id">
          <td>
            <span class="who">
              <Avatar :type="kind" :src="item.imageUrl" :name="item.name" :user-id="isUser ? item.id : null" :size="28" :admin="item.admin === true" />
            </span>
          </td>
          <td class="muted truncate">{{ isUser ? item.email : item.ownerName }}</td>
          <td v-if="!isUser" class="num">{{ item.memberCount }}</td>
          <td class="num">{{ item.activeWarns }}</td>
          <td>
            <span class="badge" :class="item.active ? 'ok' : 'bad'">{{ item.active ? 'Active' : 'Banned' }}</span>
          </td>
          <td class="muted">{{ formatDate(item.createdAt) }}</td>
          <td class="actions">
            <RowActionMenu
              v-if="canModerate(item)"
              :items="actionItems(item)"
              :label="`Actions for ${item.name}`"
              @select="runRowAction(item, $event)"
            />
            <span v-else class="muted no-action" :title="item.admin ? 'Admin account' : 'This is you'">—</span>
          </td>
        </tr>
      </tbody>
    </table>
  </div>

  <nav class="pager" aria-label="Pagination">
    <button class="btn" type="button" :disabled="page === 0 || isLoading" @click="goToPage(page - 1)">Previous</button>
    <span>Page {{ page + 1 }} of {{ pageCount }} · {{ result.total }} total</span>
    <button class="btn" type="button" :disabled="page + 1 >= pageCount || isLoading" @click="goToPage(page + 1)">Next</button>
  </nav>

  <ModerationActionDialog
    :target="dialog.target"
    :mode="dialog.mode"
    :submit-action="runAction"
    @close="closeDialog"
    @done="onActionDone"
  />
</template>

<style scoped>
.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-3);
}

.toolbar input {
  height: 40px;
  padding: 0 var(--s-3);
  font: inherit;
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
}

.toolbar input {
  flex: 1;
  min-width: 200px;
}

.notice {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  padding: var(--s-3) var(--s-4);
  font-size: var(--t-sm);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.notice.error {
  color: var(--bad);
  border-color: var(--bad);
}

.table-wrap {
  overflow-x: auto;
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.table {
  width: 100%;
  border-collapse: collapse;
  font-size: var(--t-sm);
}

.table th,
.table td {
  padding: var(--s-3) var(--s-4);
  text-align: left;
  white-space: nowrap;
  border-bottom: 1px solid var(--line);
}

.table th {
  font: 400 11px var(--f-head);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.table tbody tr:last-child td {
  border-bottom: 0;
}

.who {
  display: flex;
  align-items: center;
  gap: var(--s-3);
}

.muted {
  color: var(--tx2);
}

.truncate {
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
}

.num {
  font-variant-numeric: tabular-nums;
}

.badge {
  padding: 2px var(--s-2);
  font: 400 11px var(--f-head);
  border: 1px solid currentColor;
  border-radius: var(--r-sm);
}

.badge.ok {
  color: var(--ac);
}

.badge.bad {
  color: var(--bad);
}

.actions {
  width: 1%;
  text-align: right;
}

/* Cùng kích thước nút ba chấm để dấu gạch thẳng hàng với các nút ở hàng khác. */
.no-action {
  display: inline-grid;
  place-items: center;
  width: 36px;
  height: 36px;
}

.empty {
  padding: var(--s-6);
  text-align: center;
  color: var(--tx2);
}

.pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  font: 400 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
}

.loading-cell {
  padding: var(--s-3);
}

/* Lưới đặt ở div bên trong vì display:grid trên td làm ô mất khả năng trải qua các cột. */
.loading-rows {
  display: grid;
  gap: var(--s-2);
}
</style>
