<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import Avatar from '../../components/common/Avatar.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import CommunityPreviewCard from '../../features/community/components/CommunityPreviewCard.vue'
import CommunityForm from '../../features/community/components/CommunityForm.vue'
import CommunityTagsField from '../../features/community/components/CommunityTagsField.vue'
import DeleteCommunityDialog from '../../features/community/components/DeleteCommunityDialog.vue'
import ModerationSettings from '../../features/community/components/ModerationSettings.vue'
import RoleManager from '../../features/community/components/RoleManager.vue'
import { deleteCommunity, fetchCommunity, updateCommunity } from '../../features/community/communityApi'
import { fetchCommunityTagList } from '../../features/community/communityTagApi'

// Nhóm mục ở thanh bên trái, theo kiểu cài đặt server của Discord.
const NAV_GROUPS = [
  { title: 'Community', sections: [{ id: 'general', label: 'General' }] },
  {
    title: 'Management',
    sections: [
      { id: 'roles', label: 'Roles' },
      { id: 'moderation', label: 'Moderation' },
    ],
  },
]

const route = useRoute()
const router = useRouter()
const communityName = route.params.name

const activeSection = ref('general')
const isDirty = ref(false)
const formVersion = ref(0)
const community = ref(null)
const loadError = ref('')
const isSaving = ref(false)
const formError = ref('')
const isDeleteDialogOpen = ref(false)
// Bật tạm khi người dùng cố thoát lúc còn thay đổi chưa lưu, để thanh lưu rung nhắc nhở.
const isSaveBarShaking = ref(false)
let shakeTimer = null
const isDeleting = ref(false)
const deleteError = ref('')
const selectedTags = ref([])
const savedTags = ref([])
const tagsReady = ref(false)
const tagsLoading = ref(false)
const tagsLoadError = ref('')
// Giá trị đang nhập ở form, dùng vẽ thẻ xem trước trước khi lưu.
const livePreview = ref({ name: '', description: '', isPublic: true, imagePreviewUrl: '', bannerPreviewUrl: '' })

onMounted(async () => {
  window.addEventListener('keydown', closeOnEscape)
  try {
    const loadedCommunity = await fetchCommunity(communityName)
    if (!loadedCommunity.membership?.isOwner) {
      router.replace(`/community/${communityName}`)
      return
    }
    community.value = loadedCommunity
    await loadTags()
  } catch (error) {
    loadError.value = describeApiError(error).message
  }
})

// Tag lỗi thì không cho sửa, để lần lưu khác không ghi đè danh sách hiện có bằng mảng rỗng.
async function loadTags() {
  tagsLoading.value = true
  tagsLoadError.value = ''
  try {
    const tags = await fetchCommunityTagList(communityName)
    selectedTags.value = tags.map((tag) => tag.name)
    savedTags.value = [...selectedTags.value]
    tagsReady.value = true
  } catch (error) {
    tagsLoadError.value = describeApiError(error).message
    tagsReady.value = false
  } finally {
    tagsLoading.value = false
  }
}

onBeforeUnmount(() => {
  window.removeEventListener('keydown', closeOnEscape)
  clearTimeout(shakeTimer)
})

// Thoát cài đặt: còn thay đổi chưa lưu thì ở lại và rung thanh lưu thay vì mất dữ liệu âm thầm.
function closeSettings() {
  if (isDirty.value) {
    isSaveBarShaking.value = true
    clearTimeout(shakeTimer)
    shakeTimer = setTimeout(() => {
      isSaveBarShaking.value = false
    }, 500)
    return
  }
  router.push(`/community/${communityName}`)
}

function closeOnEscape(event) {
  // Chỉ tab General theo dõi thay đổi chưa lưu; ở Roles và Moderation, Escape thường dùng để đóng dropdown nên không được rời trang.
  if (event.key !== 'Escape' || event.defaultPrevented || activeSection.value !== 'general') return
  if (isDeleteDialogOpen.value || document.querySelector('dialog[open]')) return
  closeSettings()
}

function markDirty() {
  formError.value = ''
  isDirty.value = true
}

// Đổi key để dựng lại form từ giá trị đã lưu, bỏ mọi thay đổi chưa lưu.
function discardChanges() {
  formVersion.value++
  selectedTags.value = [...savedTags.value]
  isDirty.value = false
  formError.value = ''
}

async function handleSave({ name, shoutout, isPublic, imageUrl, bannerUrl }) {
  isSaving.value = true
  formError.value = ''
  try {
    const changes = { name, shoutout, isPublic, imageUrl, bannerUrl }
    // Chỉ gửi tags khi đã tải được danh sách hiện tại; nếu không backend giữ nguyên tags cũ.
    if (tagsReady.value) changes.tags = [...selectedTags.value]
    const savedCommunity = await updateCommunity(communityName, changes)
    router.push(`/community/${savedCommunity.name}`)
  } catch (error) {
    formError.value = describeApiError(error).message
  } finally {
    isSaving.value = false
  }
}

async function handleDelete(confirmedName) {
  isDeleting.value = true
  deleteError.value = ''
  try {
    await deleteCommunity(communityName, confirmedName)
    router.push('/explore/communities')
  } catch (error) {
    deleteError.value = describeApiError(error).message
    isDeleting.value = false
  }
}

function closeDeleteDialog() {
  isDeleteDialogOpen.value = false
  deleteError.value = ''
}
</script>

<template>
  <UserNavbar />
  <main class="page">
    <p v-if="loadError" class="load-error" role="alert">{{ loadError }}</p>

    <div v-else-if="community" class="shell">
      <aside class="rail">
        <nav class="menu" aria-label="Settings sections">
          <div class="menu-community">
            <Avatar :src="community.imageUrl" :name="communityName" :size="28" :show-name="false" :clickable="false" />
            <span>c/{{ communityName }}</span>
          </div>
          <div v-for="group in NAV_GROUPS" :key="group.title" class="menu-group">
            <p class="menu-title">{{ group.title }}</p>
            <button
              v-for="section in group.sections"
              :key="section.id"
              type="button"
              :aria-current="activeSection === section.id"
              @click="activeSection = section.id"
            >{{ section.label }}</button>
          </div>
          <div class="separator"></div>
          <button type="button" class="bad" @click="isDeleteDialogOpen = true">Delete community</button>
        </nav>
      </aside>

      <div class="content">
        <button type="button" class="close" aria-label="Close settings" @click="closeSettings">
          <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6l12 12M18 6 6 18" /></svg>
          <kbd>ESC</kbd>
        </button>

        <section v-show="activeSection === 'general'" class="panel" aria-labelledby="general-heading">
          <header>
            <h2 id="general-heading">General</h2>
            <p>Name, description, visibility, image, banner and tags.</p>
          </header>
          <div class="general-layout">
            <CommunityForm
              :key="formVersion"
              form-id="community-settings-form"
              :initial-values="community"
              submit-label="Save changes"
              hide-submit
              :busy="isSaving"
              :form-error="formError"
              @submit="handleSave"
              @edit="markDirty"
              @update:preview="livePreview = $event"
            >
              <template #after-banner>
                <CommunityTagsField
                  v-if="tagsReady"
                  v-model="selectedTags"
                  :disabled="isSaving"
                  @edit="markDirty"
                />
                <div v-else class="tags-state">
                  <p v-if="tagsLoading">Loading tags...</p>
                  <template v-else>
                    <p class="tags-error" role="alert">{{ tagsLoadError }}</p>
                    <button type="button" class="btn" @click="loadTags">Try again</button>
                  </template>
                </div>
              </template>
            </CommunityForm>
            <div class="preview-column">
              <CommunityPreviewCard
                :name="livePreview.name"
                :description="livePreview.description"
                :is-public="livePreview.isPublic"
                :image-url="livePreview.imagePreviewUrl"
                :banner-url="livePreview.bannerPreviewUrl"
                :tags="selectedTags"
                :member-count="community.memberCount ?? null"
                :created-at="community.createdAt ?? ''"
              />
            </div>
          </div>
        </section>

        <RoleManager v-if="activeSection === 'roles'" :community-name="communityName" />

        <ModerationSettings v-if="activeSection === 'moderation'" :community="community" />
      </div>
    </div>

    <div class="save-bar" :class="{ visible: isDirty && activeSection === 'general', shake: isSaveBarShaking }" role="region" aria-label="Unsaved changes" :inert="!(isDirty && activeSection === 'general')">
      <div class="save-bar-inner">
        <span>You have unsaved changes.</span>
        <button type="button" class="btn" :disabled="isSaving" @click="discardChanges">Discard</button>
        <button type="submit" form="community-settings-form" class="btn p" :disabled="isSaving" :aria-busy="isSaving">
          <span v-if="isSaving" class="spinner" aria-hidden="true"></span>
          Save changes
        </button>
      </div>
    </div>

    <DeleteCommunityDialog
      v-if="isDeleteDialogOpen"
      :community-name="communityName"
      :busy="isDeleting"
      :error-message="deleteError"
      @confirm="handleDelete"
      @cancel="closeDeleteDialog"
    />
  </main>
</template>

<style scoped>
.page {
  padding-bottom: 120px;
}

.shell {
  display: grid;
  grid-template-columns: 250px minmax(0, 1fr);
  max-width: var(--rail);
  min-height: calc(100vh - 68px);
  margin: 0 auto;
  /* Hai đường kẻ dọc trùng với đường kẻ của navbar vì cùng bề rộng --rail. */
  border-inline: 1px solid var(--line);
}

.rail {
  display: flex;
  justify-content: flex-end;
  padding: var(--s-6) var(--s-4) var(--s-6) var(--s-5);
  border-right: 1px solid var(--line);
}

.menu {
  position: sticky;
  top: 72px;
  display: grid;
  align-content: start;
  gap: 2px;
  width: 210px;
}

.menu-community {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  padding: 0 var(--s-3) var(--s-3);
  font: 600 var(--t-sm) var(--f-head);
  overflow-wrap: anywhere;
}

.menu-group {
  display: grid;
  gap: 2px;
  margin-top: var(--s-3);
}

.menu-title {
  padding: 0 var(--s-3) var(--s-1);
  font: 400 11px var(--f-head);
  color: var(--tx2);
  text-transform: uppercase;
  letter-spacing: 0.06em;
}

.menu button {
  height: 34px;
  padding: 0 var(--s-3);
  font-size: var(--t-sm);
  font-weight: 500;
  color: var(--tx2);
  text-align: left;
  border-radius: var(--r-sm);
}

.menu button:hover {
  color: var(--tx);
  background: var(--s2);
}

.menu button[aria-current='true'] {
  color: var(--tx);
  background: var(--s3);
}

.menu button.bad {
  color: var(--bad);
}

.menu button.bad:hover {
  background: color-mix(in srgb, var(--bad) 12%, transparent);
}

.separator {
  height: 1px;
  margin: var(--s-3);
  background: var(--line);
}

.content {
  position: relative;
  width: 100%;
  max-width: 1040px;
  padding: var(--s-6) var(--s-8) var(--s-6) var(--s-6);
}

.close {
  position: absolute;
  top: var(--s-6);
  right: var(--s-2);
  display: grid;
  gap: 2px;
  justify-items: center;
  color: var(--tx2);
  cursor: pointer;
  background: none;
  border: 0;
}

.close svg {
  width: 36px;
  height: 36px;
  padding: 8px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2;
  stroke-linecap: round;
  border: 2px solid currentColor;
  border-radius: 999px;
}

.close:hover {
  color: var(--tx);
}

.close kbd {
  font: 600 10px var(--f-head);
}

.panel {
  display: grid;
  gap: var(--s-4);
}

.panel > header h2 {
  font: 600 20px / 1.3 var(--f-head);
  letter-spacing: -0.02em;
}

.panel > header p {
  margin-top: 2px;
  font-size: var(--t-sm);
  color: var(--tx2);
}

.general-layout {
  display: grid;
  grid-template-columns: minmax(0, 620px) 300px;
  gap: var(--s-8);
  align-items: start;
}

.preview-column {
  position: sticky;
  top: 72px;
}

@media (max-width: 1100px) {
  .general-layout {
    grid-template-columns: minmax(0, 620px);
  }

  .preview-column {
    position: static;
    order: -1;
    max-width: 300px;
  }
}

.load-error {
  color: var(--bad);
}

.tags-state {
  display: grid;
  gap: var(--s-2);
  justify-items: start;
  font-size: var(--t-sm);
  color: var(--tx2);
}

.tags-error {
  color: var(--bad);
}

.tags-state .btn {
  height: 32px;
  padding: 0 var(--s-3);
}

.save-bar {
  position: fixed;
  right: 0;
  bottom: 0;
  left: 0;
  z-index: 30;
  background: color-mix(in srgb, var(--s1) 94%, transparent);
  border-top: 1px solid var(--line2);
  backdrop-filter: blur(8px);
  transform: translateY(110%);
  transition: transform 0.25s var(--ease);
}

.save-bar.visible {
  transform: none;
}

.save-bar.shake {
  animation: shake 0.4s;
}

@keyframes shake {
  20%,
  60% {
    transform: translateX(-6px);
  }

  40%,
  80% {
    transform: translateX(6px);
  }
}

.save-bar-inner {
  display: flex;
  gap: var(--s-3);
  align-items: center;
  justify-content: flex-end;
  max-width: 1040px;
  margin: 0 auto;
  padding: var(--s-3) var(--s-5);
}

.save-bar-inner span {
  margin-right: auto;
  font-size: var(--t-sm);
  color: var(--tx2);
}

@media (max-width: 820px) {
  .shell {
    grid-template-columns: 1fr;
  }

  .rail {
    padding: var(--s-3) var(--s-4);
    border-right: 0;
    border-bottom: 1px solid var(--line);
  }

  .menu {
    position: static;
    display: flex;
    width: 100%;
    overflow-x: auto;
  }

  .menu-community,
  .menu-title,
  .separator {
    display: none;
  }

  .menu-group {
    display: flex;
    margin: 0;
  }

  .menu button {
    flex: none;
  }

  .content {
    padding: var(--s-5) var(--s-4);
  }

  .close {
    top: var(--s-2);
    right: var(--s-2);
  }
}

@media (prefers-reduced-motion: reduce) {
  .save-bar,
  .save-bar.shake {
    transition: none;
    animation: none;
  }
}
</style>
