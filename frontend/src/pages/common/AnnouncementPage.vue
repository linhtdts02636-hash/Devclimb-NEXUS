<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { describeApiError } from '../../config/apiClient'
import GuestNavbar from '../../components/layouts/guest/GuestNavbar.vue'
import SiteFooter from '../../components/layouts/SiteFooter.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import AnnouncementCard from '../../features/announcement/components/AnnouncementCard.vue'
import AnnouncementDeleteConfirm from '../../features/announcement/components/AnnouncementDeleteConfirm.vue'
import AnnouncementDetailModal from '../../features/announcement/components/AnnouncementDetailModal.vue'
import AnnouncementFormModal from '../../features/announcement/components/AnnouncementFormModal.vue'
import {
  createAnnouncement,
  deleteAnnouncement,
  fetchAnnouncement,
  fetchAnnouncements,
  pinAnnouncement,
  unpinAnnouncement,
  updateAnnouncement,
} from '../../features/announcement/announcementApi'
import { useAnnouncementStore } from '../../features/announcement/announcementStore'
import { useAuthStore } from '../../stores/authStore'

const PAGE_SIZE = 20
const DATE_RAIL_FORMAT = new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric' })

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const announcementStore = useAnnouncementStore()

const items = ref([])
const pinnedCount = ref(0)
const hasMore = ref(false)
const nextPage = ref(0)
const isLoading = ref(true)
const isLoadingMore = ref(false)
const listError = ref('')
const actionError = ref('')

const detailOpen = ref(false)
const detailAnnouncement = ref(null)
const detailLoading = ref(false)
const detailError = ref('')

const formOpen = ref(false)
const editingAnnouncement = ref(null)
const formSaving = ref(false)
const formError = ref('')

// Trạng thái hộp thoại cảnh báo xóa cứng, tách khỏi form tạo/sửa.
const deleteOpen = ref(false)
const deleteTarget = ref(null)
const isDeleting = ref(false)
const deleteError = ref('')

let loadToken = 0
let detailToken = 0

const isAuthenticated = computed(() => authStore.status === 'authenticated')
const isAdmin = computed(() => authStore.profile?.admin === true)
const pinnedAnnouncements = computed(() => items.value.filter((item) => item.pinned))
const regularAnnouncements = computed(() => items.value.filter((item) => !item.pinned))
const canPin = computed(() => pinnedCount.value < 5)

function railDate(value) {
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '' : DATE_RAIL_FORMAT.format(date).toUpperCase()
}

function readAnnouncementId(value) {
  if (typeof value !== 'string' || !value) return null
  const id = Number(value)
  return Number.isInteger(id) && id > 0 ? id : null
}

async function loadFirstPage() {
  const currentLoad = ++loadToken
  isLoading.value = true
  listError.value = ''
  try {
    const data = await fetchAnnouncements({ page: 0, size: PAGE_SIZE })
    if (currentLoad !== loadToken) return
    items.value = Array.isArray(data?.items) ? data.items : []
    pinnedCount.value = Number(data?.pinnedCount) || 0
    hasMore.value = Boolean(data?.hasMore)
    nextPage.value = 1
  } catch (error) {
    if (currentLoad !== loadToken) return
    listError.value = describeApiError(error).message
  } finally {
    if (currentLoad === loadToken) isLoading.value = false
  }
}

async function loadMore() {
  if (isLoadingMore.value) return
  const currentLoad = loadToken
  isLoadingMore.value = true
  actionError.value = ''
  try {
    const data = await fetchAnnouncements({ page: nextPage.value, size: PAGE_SIZE })
    if (currentLoad !== loadToken) return
    items.value = [...items.value, ...(Array.isArray(data?.items) ? data.items : [])]
    pinnedCount.value = Number(data?.pinnedCount) || 0
    hasMore.value = Boolean(data?.hasMore)
    nextPage.value += 1
  } catch (error) {
    actionError.value = describeApiError(error).message
  } finally {
    isLoadingMore.value = false
  }
}

async function openAnnouncementById(announcementId) {
  const currentLoad = ++detailToken
  detailOpen.value = true
  detailError.value = ''
  detailAnnouncement.value = items.value.find((item) => item.id === announcementId) ?? null
  detailLoading.value = true
  try {
    const full = await fetchAnnouncement(announcementId)
    if (currentLoad !== detailToken) return
    detailAnnouncement.value = full
  } catch (error) {
    if (currentLoad !== detailToken) return
    detailError.value = describeApiError(error).message
  } finally {
    if (currentLoad === detailToken) detailLoading.value = false
  }
}

function removeAnnouncementQuery() {
  if (route.name !== 'announcements' || !route.query.announcement) return
  const query = { ...route.query }
  delete query.announcement
  router.replace({ name: 'announcements', query })
}

function closeDetail() {
  detailToken += 1
  detailOpen.value = false
  detailAnnouncement.value = null
  detailError.value = ''
  detailLoading.value = false
  removeAnnouncementQuery()
}

function openCreate() {
  editingAnnouncement.value = null
  formError.value = ''
  formOpen.value = true
}

async function openEdit(announcement) {
  actionError.value = ''
  try {
    const full = announcement.content ? announcement : await fetchAnnouncement(announcement.id)
    detailOpen.value = false
    removeAnnouncementQuery()
    editingAnnouncement.value = full
    formError.value = ''
    formOpen.value = true
  } catch (error) {
    actionError.value = describeApiError(error).message
  }
}

function closeForm() {
  formOpen.value = false
  editingAnnouncement.value = null
  formError.value = ''
  formSaving.value = false
}

// Mở hộp thoại cảnh báo trước khi xóa; không xóa ngay để tránh bấm nhầm icon.
function openDeleteConfirm(announcement) {
  deleteTarget.value = announcement
  deleteError.value = ''
  deleteOpen.value = true
}

// Chặn đóng hộp thoại khi request xóa đang chạy để tránh thao tác dở dang.
function closeDeleteConfirm() {
  if (isDeleting.value) return
  deleteOpen.value = false
  deleteTarget.value = null
  deleteError.value = ''
}

async function confirmDelete() {
  if (!deleteTarget.value) return
  isDeleting.value = true
  deleteError.value = ''
  try {
    // Xóa cứng rồi tải lại trang đầu; tb liền trước theo thứ tự tạo tự trượt vào vị trí cũ.
    await deleteAnnouncement(deleteTarget.value.id)
    deleteOpen.value = false
    deleteTarget.value = null
    await loadFirstPage()
    // Làm mới ribbon dùng chung để tb bị xóa biến mất ở mọi trang đang mở.
    await announcementStore.refreshRibbon()
  } catch (error) {
    deleteError.value = describeApiError(error).message
  } finally {
    isDeleting.value = false
  }
}

async function submitForm(payload) {
  formSaving.value = true
  formError.value = ''
  try {
    if (editingAnnouncement.value) {
      await updateAnnouncement(editingAnnouncement.value.id, payload)
    } else {
      await createAnnouncement(payload)
    }
    formOpen.value = false
    editingAnnouncement.value = null
    await loadFirstPage()
    await announcementStore.refreshRibbon()
  } catch (error) {
    formError.value = describeApiError(error).message
  } finally {
    formSaving.value = false
  }
}

async function togglePin(announcement) {
  actionError.value = ''
  try {
    if (announcement.pinned) {
      await unpinAnnouncement(announcement.id)
    } else {
      await pinAnnouncement(announcement.id)
    }
    await loadFirstPage()
    if (detailOpen.value && detailAnnouncement.value?.id === announcement.id) {
      detailAnnouncement.value = { ...detailAnnouncement.value, pinned: !announcement.pinned }
    }
    // Ghim không đổi thời hạn ribbon, nhưng làm mới để đồng bộ trạng thái nếu cần.
    announcementStore.refreshRibbon()
  } catch (error) {
    actionError.value = describeApiError(error).message
  }
}

watch(
  () => route.query.announcement,
  (value) => {
    const announcementId = readAnnouncementId(value)
    if (announcementId) openAnnouncementById(announcementId)
  },
)

onMounted(() => {
  authStore.initialize()
  loadFirstPage()
  const announcementId = readAnnouncementId(route.query.announcement)
  if (announcementId) openAnnouncementById(announcementId)
})
</script>

<template>
  <div class="announcement-page">
    <UserNavbar v-if="isAuthenticated" />
    <GuestNavbar v-else />

    <main class="page-rail">
      <header class="page-head">
        <div class="head-copy">
          <p class="eyebrow">Changelog</p>
          <h1>Announcements</h1>
          <p class="lede">Product updates, maintenance windows, and platform news.</p>
        </div>
        <div v-if="isAdmin" class="head-actions">
          <span class="admin-badge">Admin</span>
          <button type="button" class="btn p" @click="openCreate">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M12 5v14M5 12h14" />
            </svg>
            Create announcement
          </button>
        </div>
      </header>

      <p v-if="isAdmin && pinnedCount >= 5" class="pin-limit">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M9 4h6l-1 6 3 3v2H7v-2l3-3-1-6zM12 15v5" />
        </svg>
        5 of 5 announcements pinned. Unpin one to pin another.
      </p>

      <div v-if="actionError" class="action-error" role="alert">
        <span>{{ actionError }}</span>
        <button type="button" aria-label="Dismiss error" @click="actionError = ''">×</button>
      </div>

      <div v-if="isLoading" class="feed" aria-label="Loading announcements">
        <span v-for="index in 3" :key="index" class="skeleton-card"></span>
      </div>

      <div v-else-if="listError" class="state-block" role="alert">
        <p class="state-title">Could not load announcements</p>
        <p class="state-copy">{{ listError }}</p>
        <button type="button" class="btn" @click="loadFirstPage">Retry</button>
      </div>

      <section v-else-if="items.length === 0" class="empty-state">
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M4 5h16v14H4zM8 9h8M8 13h8M8 17h5" />
        </svg>
        <h2>No announcements yet</h2>
        <p>Platform updates will appear here.</p>
        <button v-if="isAdmin" type="button" class="btn p" @click="openCreate">
          Create the first announcement
        </button>
      </section>

      <template v-else>
        <section v-if="pinnedAnnouncements.length" class="feed-section">
          <h2 class="section-label">
            <svg viewBox="0 0 24 24" aria-hidden="true">
              <path d="M9 4h6l-1 6 3 3v2H7v-2l3-3-1-6zM12 15v5" />
            </svg>
            Pinned
          </h2>
          <div class="feed">
            <div v-for="announcement in pinnedAnnouncements" :key="announcement.id" class="feed-row">
              <time class="date-rail" :datetime="announcement.createdAt">{{ railDate(announcement.createdAt) }}</time>
              <AnnouncementCard
                :announcement="announcement"
                :admin="isAdmin"
                :can-pin="canPin"
                @open="openAnnouncementById(announcement.id)"
                @edit="openEdit(announcement)"
                @delete="openDeleteConfirm(announcement)"
                @pin="togglePin(announcement)"
                @unpin="togglePin(announcement)"
              />
            </div>
          </div>
        </section>

        <section v-if="regularAnnouncements.length" class="feed-section">
          <h2 class="section-label">All announcements</h2>
          <div class="feed">
            <div v-for="announcement in regularAnnouncements" :key="announcement.id" class="feed-row">
              <time class="date-rail" :datetime="announcement.createdAt">{{ railDate(announcement.createdAt) }}</time>
              <AnnouncementCard
                :announcement="announcement"
                :admin="isAdmin"
                :can-pin="canPin"
                @open="openAnnouncementById(announcement.id)"
                @edit="openEdit(announcement)"
                @delete="openDeleteConfirm(announcement)"
                @pin="togglePin(announcement)"
                @unpin="togglePin(announcement)"
              />
            </div>
          </div>
        </section>

        <div v-if="hasMore" class="more-wrap">
          <button type="button" class="btn" :disabled="isLoadingMore" @click="loadMore">
            {{ isLoadingMore ? 'Loading…' : 'Load more' }}
          </button>
        </div>
      </template>
    </main>

    <SiteFooter />

    <AnnouncementDetailModal
      :open="detailOpen"
      :announcement="detailAnnouncement"
      :admin="isAdmin"
      :can-pin="canPin"
      :loading="detailLoading"
      :error="detailError"
      @close="closeDetail"
      @edit="openEdit"
      @pin="togglePin"
      @unpin="togglePin"
    />

    <AnnouncementFormModal
      :open="formOpen"
      :announcement="editingAnnouncement"
      :saving="formSaving"
      :error="formError"
      @close="closeForm"
      @submit="submitForm"
    />

    <AnnouncementDeleteConfirm
      :open="deleteOpen"
      :announcement="deleteTarget"
      :deleting="isDeleting"
      :error="deleteError"
      @close="closeDeleteConfirm"
      @confirm="confirmDelete"
    />
  </div>
</template>

<style scoped>
.announcement-page {
  display: flex;
  min-height: 100svh;
  flex-direction: column;
  background: var(--bg);
}

.page-rail {
  width: 100%;
  max-width: 1080px;
  flex: 1;
  margin: 0 auto;
  padding: var(--s-7) var(--s-6) var(--s-8);
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--s-4);
  padding-bottom: var(--s-5);
  border-bottom: 1px solid var(--line);
}

.head-copy {
  display: flex;
  flex-direction: column;
  gap: var(--s-2);
}

.eyebrow {
  color: var(--tx2);
  font: 500 11px / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

h1 {
  font: 600 32px / 1.15 var(--f-head);
  letter-spacing: -0.03em;
}

.lede {
  color: var(--tx2);
  font-size: 15px;
}

.head-actions {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  flex: none;
}

.admin-badge {
  padding: 3px 8px;
  border: 1px solid var(--line2);
  border-radius: 999px;
  color: var(--tx2);
  font: 500 10px / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.head-actions .btn svg,
.pin-limit svg,
.state-block svg,
.empty-state svg,
.section-label svg {
  width: 15px;
  height: 15px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.pin-limit {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: var(--s-4);
  padding: 10px 12px;
  border: 1px solid color-mix(in srgb, var(--warn) 28%, transparent);
  border-radius: var(--r-sm);
  background: color-mix(in srgb, var(--warn) 8%, transparent);
  color: var(--warn);
  font-size: var(--t-xs);
}

.action-error {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-3);
  margin-top: var(--s-4);
  padding: 10px 12px;
  border: 1px solid color-mix(in srgb, var(--bad) 28%, transparent);
  border-radius: var(--r-sm);
  background: color-mix(in srgb, var(--bad) 8%, transparent);
  color: var(--bad);
  font-size: var(--t-xs);
}

.action-error button {
  color: inherit;
  font-size: 18px;
  line-height: 1;
}

.feed-section {
  display: flex;
  flex-direction: column;
  gap: var(--s-3);
  margin-top: var(--s-6);
}

.section-label {
  display: flex;
  align-items: center;
  gap: 6px;
  color: var(--tx2);
  font: 500 11px / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
}

.feed {
  display: flex;
  flex-direction: column;
  gap: var(--s-2);
}

.feed-row {
  display: grid;
  grid-template-columns: 96px minmax(0, 1fr);
  gap: var(--s-4);
  align-items: start;
}

.date-rail {
  padding-top: 20px;
  color: var(--tx3);
  font: 500 10px / 1.4 var(--f-mono);
  letter-spacing: 0.06em;
  text-align: right;
}

.more-wrap {
  display: flex;
  justify-content: center;
  margin-top: var(--s-5);
}

.state-block,
.empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: var(--s-3);
  margin-top: var(--s-6);
  padding: var(--s-8) var(--s-5);
  border: 1px dashed var(--line2);
  border-radius: var(--r-lg);
  background: var(--s1);
  text-align: center;
}

.empty-state svg {
  width: 28px;
  height: 28px;
  color: var(--tx3);
}

.empty-state h2 {
  font: 600 20px / 1.2 var(--f-head);
  letter-spacing: -0.02em;
}

.state-title {
  font: 600 18px / 1.2 var(--f-head);
}

.state-copy,
.empty-state p {
  color: var(--tx2);
  font-size: var(--t-sm);
}

.skeleton-card {
  display: block;
  height: 148px;
  border: 1px solid var(--line);
  border-radius: var(--r);
  background: linear-gradient(90deg, var(--s1), var(--s2), var(--s1));
  background-size: 200% 100%;
  animation: shimmer 1.4s linear infinite;
}

@keyframes shimmer {
  to {
    background-position: -200% 0;
  }
}

@media (max-width: 760px) {
  .page-rail {
    padding: var(--s-5) var(--s-4) var(--s-7);
  }

  .page-head {
    flex-direction: column;
    align-items: stretch;
  }

  .head-actions {
    justify-content: space-between;
  }

  h1 {
    font-size: 27px;
  }
}

@media (max-width: 600px) {
  .feed-row {
    grid-template-columns: minmax(0, 1fr);
    gap: 4px;
  }

  .date-rail {
    padding-top: 0;
    padding-left: 2px;
    text-align: left;
  }
}
</style>
