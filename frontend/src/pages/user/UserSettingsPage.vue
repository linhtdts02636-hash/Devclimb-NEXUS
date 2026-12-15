<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Avatar from '../../components/common/Avatar.vue'
import BaseModal from '../../components/common/BaseModal.vue'
import ImageCropDialog from '../../components/common/ImageCropDialog.vue'
import RichTextEditor from '../../components/common/RichTextEditor.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import '../../styles/richText.css'
import { isRichHtml, sanitizeRichHtml } from '../../utils/sanitizeRichHtml'
import { describeApiError } from '../../config/apiClient'
import { uploadImage } from '../../config/uploadApi'
import { describeAuthError } from '../../features/auth/authErrors'
import { changePassword, hasPasswordProvider } from '../../features/auth/authService'
import {
  deactivateMyAccount,
  fetchMyWarnings,
  fetchUserProfile,
  updateMyEmail,
  updateMyProfile,
} from '../../features/user/userApi'
import { useAuthStore } from '../../stores/authStore'

const MAX_DISPLAY_NAME_LENGTH = 50
const MAX_BIO_LENGTH = 160
const MIN_PASSWORD_LENGTH = 8
const ALLOWED_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const MAXIMUM_SOURCE_BYTES = 20 * 1024 * 1024
const CROP_TARGETS = {
  AVATAR: { width: 400, height: 400, title: 'Crop avatar', purpose: 'AVATAR' },
  USER_BANNER: { width: 1500, height: 500, title: 'Crop banner', purpose: 'USER_BANNER' },
}

const router = useRouter()
const authStore = useAuthStore()

// Trạng thái tải dữ liệu ban đầu cho hồ sơ và danh sách cảnh cáo.
const isLoading = ref(true)
const loadError = ref('')
const warningsError = ref('')

// Trạng thái hồ sơ công khai đồng bộ với backend.
const profile = ref({
  id: authStore.profile?.id ?? null,
  name: authStore.profile?.name ?? '',
  email: authStore.profile?.email ?? '',
  bio: '',
  imageUrl: authStore.profile?.imageUrl ?? '',
  bannerUrl: '',
})
const isProfileModalOpen = ref(false)
const displayName = ref('')
const bio = ref('')
const isSavingProfile = ref(false)
const profileStatus = ref('')
const profileError = ref('')

// Trạng thái cắt và tải ảnh đại diện / ảnh bìa lên R2.
const bannerInputRef = ref(null)
const avatarInputRef = ref(null)
const pendingCrop = ref(null)
const isUploadingMedia = ref(false)
const mediaError = ref('')

// Trạng thái đổi email (đồng bộ backend + Firebase).
const isEmailModalOpen = ref(false)
const emailInput = ref('')
const isUpdatingEmail = ref(false)
const emailError = ref('')

// Trạng thái đổi mật khẩu (qua Firebase Auth).
const isPasswordModalOpen = ref(false)
const currentPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const isUpdatingPassword = ref(false)
const securityStatus = ref('')
const passwordError = ref('')

// Danh sách cảnh cáo từ hệ thống và cộng đồng.
const warns = ref([])

// Trạng thái hộp thoại vô hiệu hoá tài khoản.
const isDeleteDialogOpen = ref(false)
const isDeactivating = ref(false)
const deactivateError = ref('')

const activeWarnCount = computed(() => warns.value.filter((item) => item.active).length)
const isGoodStanding = computed(() => activeWarnCount.value === 0)
const canChangePassword = computed(() => hasPasswordProvider())

function syncAuthProfile(updated) {
  if (!authStore.profile) return
  authStore.profile = {
    ...authStore.profile,
    name: updated.name ?? authStore.profile.name,
    email: updated.email ?? authStore.profile.email,
    imageUrl: updated.imageUrl !== undefined ? updated.imageUrl : authStore.profile.imageUrl,
  }
}

async function loadSettingsData() {
  const userId = authStore.profile?.id
  if (!userId) {
    loadError.value = 'Could not determine your account.'
    isLoading.value = false
    return
  }

  isLoading.value = true
  loadError.value = ''
  warningsError.value = ''

  try {
    const [profileResult, warningsResult] = await Promise.allSettled([
      fetchUserProfile(userId),
      fetchMyWarnings(),
    ])

    if (profileResult.status === 'rejected') {
      loadError.value = describeApiError(profileResult.reason).message
      return
    }

    const loaded = profileResult.value
    profile.value = {
      id: loaded.id,
      name: loaded.name ?? '',
      email: authStore.profile?.email ?? '',
      bio: loaded.bio ?? '',
      imageUrl: loaded.imageUrl ?? '',
      bannerUrl: loaded.bannerUrl ?? '',
    }

    if (warningsResult.status === 'fulfilled') {
      warns.value = Array.isArray(warningsResult.value) ? warningsResult.value : []
    } else {
      warningsError.value = describeApiError(warningsResult.reason).message
    }
  } finally {
    isLoading.value = false
  }
}

function handleFileSelect(event, kind) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return

  mediaError.value = ''
  profileStatus.value = ''
  if (!ALLOWED_IMAGE_TYPES.includes(file.type) || file.size > MAXIMUM_SOURCE_BYTES) {
    mediaError.value = 'Use a JPEG, PNG or WebP image up to 20 MB.'
    return
  }
  pendingCrop.value = { file, ...CROP_TARGETS[kind] }
}

async function handleCropConfirm(croppedFile) {
  const target = pendingCrop.value
  pendingCrop.value = null
  if (!target) return

  isUploadingMedia.value = true
  mediaError.value = ''
  profileStatus.value = ''
  try {
    const uploadedUrl = await uploadImage(target.purpose, croppedFile)
    const nextPayload = {
      name: profile.value.name,
      bio: profile.value.bio,
      imageUrl: target.purpose === 'AVATAR' ? uploadedUrl : profile.value.imageUrl || null,
      bannerUrl: target.purpose === 'USER_BANNER' ? uploadedUrl : profile.value.bannerUrl || null,
    }
    const saved = await updateMyProfile(nextPayload)
    profile.value.imageUrl = saved.imageUrl ?? ''
    profile.value.bannerUrl = saved.bannerUrl ?? ''
    syncAuthProfile(saved)
    profileStatus.value = target.purpose === 'AVATAR' ? 'Avatar updated.' : 'Banner updated.'
  } catch (error) {
    mediaError.value = describeApiError(error).message
  } finally {
    isUploadingMedia.value = false
  }
}

async function removeBanner() {
  if (isUploadingMedia.value) return
  isUploadingMedia.value = true
  mediaError.value = ''
  profileStatus.value = ''
  try {
    const saved = await updateMyProfile({
      name: profile.value.name,
      bio: profile.value.bio,
      imageUrl: profile.value.imageUrl || null,
      bannerUrl: '',
    })
    profile.value.bannerUrl = saved.bannerUrl ?? ''
    syncAuthProfile(saved)
    profileStatus.value = 'Banner removed.'
  } catch (error) {
    mediaError.value = describeApiError(error).message
  } finally {
    isUploadingMedia.value = false
  }
}

function openProfileModal() {
  displayName.value = profile.value.name
  bio.value = profile.value.bio
  profileError.value = ''
  profileStatus.value = ''
  isProfileModalOpen.value = true
}

function closeProfileModal(nextOpen = false) {
  if (isSavingProfile.value) return
  isProfileModalOpen.value = nextOpen
  if (!nextOpen) {
    profileError.value = ''
    displayName.value = profile.value.name
    bio.value = profile.value.bio
  }
}

async function handleSaveProfile() {
  if (isSavingProfile.value) return
  profileError.value = ''
  profileStatus.value = ''
  const trimmedName = displayName.value.trim()
  if (!trimmedName) {
    profileError.value = 'Display name cannot be empty.'
    return
  }
  const rawBio = (bio.value || '').trim()
  const bioPlain = rawBio.replace(/<[^>]*>/g, ' ').replace(/&nbsp;/gi, ' ').trim()
  const normalizedBio = bioPlain || /<img\b/i.test(rawBio) ? rawBio : ''
  if (normalizedBio.length > MAX_BIO_LENGTH) {
    profileError.value = `Bio cannot exceed ${MAX_BIO_LENGTH} characters.`
    return
  }

  isSavingProfile.value = true
  try {
    const saved = await updateMyProfile({
      name: trimmedName,
      bio: normalizedBio,
      imageUrl: profile.value.imageUrl || null,
      bannerUrl: profile.value.bannerUrl || null,
    })
    profile.value.name = saved.name ?? trimmedName
    profile.value.bio = saved.bio ?? ''
    syncAuthProfile(saved)
    isProfileModalOpen.value = false
    profileStatus.value = 'Profile updated.'
  } catch (error) {
    profileError.value = describeApiError(error).message
  } finally {
    isSavingProfile.value = false
  }
}

function openEmailModal() {
  emailInput.value = profile.value.email
  emailError.value = ''
  securityStatus.value = ''
  isEmailModalOpen.value = true
}

function closeEmailModal(nextOpen = false) {
  if (isUpdatingEmail.value) return
  isEmailModalOpen.value = nextOpen
  if (!nextOpen) {
    emailError.value = ''
  }
}

async function handleUpdateEmail() {
  if (isUpdatingEmail.value) return
  emailError.value = ''
  securityStatus.value = ''

  const trimmedEmail = emailInput.value.trim()
  if (!trimmedEmail || !trimmedEmail.includes('@')) {
    emailError.value = 'Enter a valid email address.'
    return
  }

  isUpdatingEmail.value = true
  try {
    const updated = await updateMyEmail(trimmedEmail)
    profile.value.email = updated.email ?? trimmedEmail
    syncAuthProfile(updated)
    isEmailModalOpen.value = false
    securityStatus.value = 'Email updated.'
  } catch (error) {
    emailError.value = describeApiError(error).message
  } finally {
    isUpdatingEmail.value = false
  }
}

function openPasswordModal() {
  passwordError.value = ''
  securityStatus.value = ''
  isPasswordModalOpen.value = true
}

function closePasswordModal(nextOpen = false) {
  if (isUpdatingPassword.value) return
  isPasswordModalOpen.value = nextOpen
  if (!nextOpen) {
    passwordError.value = ''
    currentPassword.value = ''
    newPassword.value = ''
    confirmPassword.value = ''
  }
}

async function handleUpdatePassword() {
  if (isUpdatingPassword.value) return
  passwordError.value = ''
  securityStatus.value = ''

  if (!currentPassword.value) {
    passwordError.value = 'Enter your current password.'
    return
  }
  if (newPassword.value.length < MIN_PASSWORD_LENGTH) {
    passwordError.value = `New password must be at least ${MIN_PASSWORD_LENGTH} characters.`
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    passwordError.value = 'New password and confirmation do not match.'
    return
  }

  isUpdatingPassword.value = true
  try {
    await changePassword({
      currentPassword: currentPassword.value,
      newPassword: newPassword.value,
    })
    currentPassword.value = ''
    newPassword.value = ''
    confirmPassword.value = ''
    isPasswordModalOpen.value = false
    securityStatus.value = 'Password updated.'
  } catch (error) {
    passwordError.value = describeAuthError(error)?.message ?? 'Could not update password.'
  } finally {
    isUpdatingPassword.value = false
  }
}

function closeDeleteDialog(nextOpen = false) {
  if (isDeactivating.value) return
  isDeleteDialogOpen.value = nextOpen
  if (!nextOpen) {
    deactivateError.value = ''
  }
}

async function handleConfirmDelete() {
  if (isDeactivating.value) return
  isDeactivating.value = true
  deactivateError.value = ''
  try {
    await deactivateMyAccount()
    isDeleteDialogOpen.value = false
    await authStore.logout()
    router.push('/login')
  } catch (error) {
    deactivateError.value = describeApiError(error).message
  } finally {
    isDeactivating.value = false
  }
}

function formatDate(value) {
  if (!value) return '—'
  return new Date(value).toISOString().slice(0, 10)
}

function formatWarnPeriod(warn) {
  return `${formatDate(warn.issuedAt)} — ${formatDate(warn.expiresAt)}`
}

const THEME_STORAGE_KEY = 'dc-theme'
const currentTheme = ref(document.documentElement.dataset.theme === 'dark' ? 'dark' : 'light')

function setTheme(nextTheme) {
  if (nextTheme !== 'light' && nextTheme !== 'dark') return
  currentTheme.value = nextTheme
  document.documentElement.dataset.theme = nextTheme
  window.dispatchEvent(new CustomEvent('themechange', { detail: nextTheme }))
  try {
    localStorage.setItem(THEME_STORAGE_KEY, nextTheme)
  } catch {
    // Trình duyệt ẩn danh có thể chặn localStorage; giao diện vẫn được áp dụng trong phiên hiện tại.
  }
}

function handleExternalThemeChange(event) {
  const next = event?.detail || document.documentElement.dataset.theme
  if (next === 'light' || next === 'dark') {
    currentTheme.value = next
  }
}

onMounted(() => {
  window.addEventListener('themechange', handleExternalThemeChange)
  loadSettingsData()
})

onBeforeUnmount(() => {
  window.removeEventListener('themechange', handleExternalThemeChange)
})
</script>

<template>
  <UserNavbar />
  <main class="page">
    <header class="page-head">
      <div>
        <div class="eyebrow">SETTINGS</div>
        <h1>Profile &amp; Account Settings</h1>
      </div>
    </header>

    <div v-if="isLoading" class="loading-skeleton">
      <SkeletonCard height="160px" label="Loading settings" />
      <SkeletonCard height="240px" />
    </div>
    <div v-else-if="loadError" class="card">
      <p class="msg error" role="alert">{{ loadError }}</p>
      <div class="retry-actions">
        <button type="button" class="btn sm" @click="loadSettingsData">Retry</button>
      </div>
    </div>

    <div v-else class="sections">
      <!-- 1. Hồ sơ công khai -->
      <section class="panel" aria-labelledby="profile-heading">
        <header class="panel-head">
        </header>

        <div class="card divide">
          <div class="profile-media-block">
            <div class="media-editor">
              <div
                class="banner-box"
                :style="profile.bannerUrl ? { backgroundImage: `url(${profile.bannerUrl})` } : null"
              >
                <input
                  ref="bannerInputRef"
                  type="file"
                  accept="image/png,image/jpeg,image/webp"
                  class="file-input"
                  aria-label="Choose banner image"
                  :disabled="isUploadingMedia"
                  @change="handleFileSelect($event, 'USER_BANNER')"
                />
                <div class="banner-actions">
                  <button
                    type="button"
                    class="btn sm"
                    :disabled="isUploadingMedia"
                    @click="bannerInputRef?.click()"
                  >
                    {{ isUploadingMedia ? 'Uploading...' : 'Change Banner' }}
                  </button>
                  <button
                    v-if="profile.bannerUrl"
                    type="button"
                    class="btn sm ghost"
                    :disabled="isUploadingMedia"
                    @click="removeBanner"
                  >
                    Remove
                  </button>
                </div>
              </div>

              <div class="avatar-row">
                <div class="avatar-frame">
                  <Avatar
                    type="user"
                    :src="profile.imageUrl"
                    :name="profile.name || profile.email"
                    :size="72"
                    :show-name="false"
                    :clickable="false"
                  />
                </div>
                <div class="avatar-actions">
                  <input
                    ref="avatarInputRef"
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    class="file-input"
                    aria-label="Choose avatar image"
                    :disabled="isUploadingMedia"
                    @change="handleFileSelect($event, 'AVATAR')"
                  />
                  <button
                    type="button"
                    class="btn sm"
                    :disabled="isUploadingMedia"
                    @click="avatarInputRef?.click()"
                  >
                    Upload Avatar
                  </button>
                  <p class="hint">PNG, JPG, WebP up to 20MB</p>
                </div>
              </div>
            </div>
            <p v-if="mediaError" class="msg error media-msg" role="alert">{{ mediaError }}</p>
          </div>

          <div class="profile-summary-row">
            <div class="profile-summary">
              <div>
                <div class="label">DISPLAY NAME</div>
                <div class="summary-value" data-test="current-display-name">{{ profile.name }}</div>
              </div>
              <div>
                <div class="label">BIO</div>
                <div
                  v-if="profile.bio && isRichHtml(profile.bio)"
                  class="summary-bio rich-content"
                  data-test="current-bio"
                  v-html="sanitizeRichHtml(profile.bio)"
                ></div>
                <p v-else class="summary-bio" data-test="current-bio">{{ profile.bio || 'No bio set.' }}</p>
              </div>
            </div>
            <button
              type="button"
              class="btn sm"
              data-test="open-profile-modal-btn"
              @click="openProfileModal"
            >
              Edit Profile
            </button>
          </div>

          <p v-if="profileStatus" class="msg ok row-msg" role="status">{{ profileStatus }}</p>
        </div>
      </section>

      <!-- 2. Giao diện (Light / Dark) -->
      <section class="panel" aria-labelledby="appearance-heading">
        <header class="panel-head">
          <div>
            <h2 id="appearance-heading">Appearance</h2>
            <p>Choose between light and dark mode.</p>
          </div>
        </header>

        <div class="card theme-card-wrap">
          <div class="theme-cards" role="group" aria-label="Theme mode">
            <button
              type="button"
              class="theme-card"
              :class="{ active: currentTheme === 'light' }"
              :aria-pressed="currentTheme === 'light'"
              data-test="theme-light-btn"
              @click="setTheme('light')"
            >
              <div class="theme-preview theme-preview--light" aria-hidden="true">
                <div class="tp-nav">
                  <span class="tp-dot"></span>
                  <span class="tp-bar tp-bar--short"></span>
                  <span class="tp-pill"></span>
                </div>
                <div class="tp-surface">
                  <div class="tp-bar tp-bar--title"></div>
                  <div class="tp-bar"></div>
                  <div class="tp-row">
                    <span class="tp-chip"></span>
                    <span class="tp-btn"></span>
                  </div>
                </div>
              </div>
              <div class="theme-card-foot">
                <span class="theme-card-title">Light</span>
                <span class="theme-card-state">{{ currentTheme === 'light' ? 'Active' : 'Select' }}</span>
              </div>
            </button>

            <button
              type="button"
              class="theme-card"
              :class="{ active: currentTheme === 'dark' }"
              :aria-pressed="currentTheme === 'dark'"
              data-test="theme-dark-btn"
              @click="setTheme('dark')"
            >
              <div class="theme-preview theme-preview--dark" aria-hidden="true">
                <div class="tp-nav">
                  <span class="tp-dot"></span>
                  <span class="tp-bar tp-bar--short"></span>
                  <span class="tp-pill"></span>
                </div>
                <div class="tp-surface">
                  <div class="tp-bar tp-bar--title"></div>
                  <div class="tp-bar"></div>
                  <div class="tp-row">
                    <span class="tp-chip"></span>
                    <span class="tp-btn"></span>
                  </div>
                </div>
              </div>
              <div class="theme-card-foot">
                <span class="theme-card-title">Dark</span>
                <span class="theme-card-state">{{ currentTheme === 'dark' ? 'Active' : 'Select' }}</span>
              </div>
            </button>
          </div>
        </div>
      </section>

      <!-- 3. Tài khoản & bảo mật -->
      <section class="panel" aria-labelledby="security-heading">
        <header class="panel-head">
          <div>
            <h2 id="security-heading">Account &amp; Security</h2>
            <p>Manage your email address and password.</p>
          </div>
        </header>

        <div class="card divide">
          <div class="security-row">
            <div>
              <div class="label">EMAIL ADDRESS</div>
              <div class="value-row">
                <span class="mono-data" data-test="current-email">{{ profile.email }}</span>
              </div>
            </div>
            <button
              type="button"
              class="btn sm"
              data-test="open-email-modal-btn"
              @click="openEmailModal"
            >
              Change Email
            </button>
          </div>

          <div class="security-block">
            <div class="security-row">
              <div>
                <div class="label">PASSWORD</div>
                <div class="mono-data muted">
                  {{ canChangePassword ? '••••••••••••••••••••' : 'Managed by your social sign-in provider' }}
                </div>
              </div>
              <button
                v-if="canChangePassword"
                type="button"
                class="btn sm"
                data-test="open-password-modal-btn"
                @click="openPasswordModal"
              >
                Change Password
              </button>
            </div>
          </div>

          <p v-if="securityStatus" class="msg ok row-msg" role="status">{{ securityStatus }}</p>
        </div>
      </section>

      <!-- 3. Trạng thái tài khoản & bảng cảnh cáo -->
      <section class="panel" aria-labelledby="warns-heading">
        <header class="panel-head">
          <div>
            <h2 id="warns-heading">Account Status &amp; Warns</h2>
            <p>Review moderation notices and active warnings.</p>
          </div>
          <span class="badge" :class="isGoodStanding ? 'ok' : 'warn'" data-test="standing-badge">
            {{ isGoodStanding ? 'GOOD STANDING' : 'WARNING ACTIVE' }}
          </span>
        </header>

        <div class="card divide">
          <div class="stats-grid">
            <div class="stat-box">
              <div class="label">ACTIVE WARNINGS</div>
              <div class="stat-value" data-test="active-warns-count">
                {{ activeWarnCount }} Active {{ activeWarnCount === 1 ? 'Warning' : 'Warnings' }}
              </div>
            </div>
            <div class="stat-box">
              <div class="label">TOTAL RECORDS</div>
              <div class="stat-value">
                {{ warns.length }} {{ warns.length === 1 ? 'Record' : 'Records' }}
              </div>
            </div>
          </div>

          <p v-if="warningsError" class="msg error row-msg" role="alert">{{ warningsError }}</p>

          <div v-else class="table-wrap">
            <table class="table" aria-label="Account warns">
              <thead>
                <tr>
                  <th scope="col">Reason</th>
                  <th scope="col">Source</th>
                  <th scope="col">Issued by</th>
                  <th scope="col">Type</th>
                  <th scope="col">Period</th>
                  <th scope="col">Status</th>
                </tr>
              </thead>
              <tbody>
                <tr v-if="!warns.length">
                  <td colspan="6" class="empty">No active warnings or moderation notices on this account.</td>
                </tr>
                <tr v-for="warn in warns" :key="`${warn.type}-${warn.id}`">
                  <td class="reason-cell">{{ warn.reason }}</td>
                  <td class="mono-cell">{{ warn.source }}</td>
                  <td class="mono-cell">@{{ warn.issuedBy }}</td>
                  <td>{{ warn.type }}</td>
                  <td class="mono-cell">{{ formatWarnPeriod(warn) }}</td>
                  <td>
                    <span class="badge" :class="warn.active ? 'warn' : 'muted'">
                      {{ warn.active ? 'ACTIVE' : 'EXPIRED' }}
                    </span>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </section>

      <!-- 4. Vùng nguy hiểm -->
      <section class="panel" aria-labelledby="danger-heading">
        <header class="panel-head">
          <div>
            <h2 id="danger-heading" class="bad-title">Danger Zone</h2>
            <p>These actions cannot be undone.</p>
          </div>
        </header>

        <div class="card danger-zone">
          <div class="danger-row">
            <div>
              <h3>Deactivate Account</h3>
              <p>
                Deactivate your DevClimb Nexus account, clear your public profile, and sign out of all sessions.
              </p>
            </div>
            <button
              type="button"
              class="btn delete"
              data-test="delete-account-btn"
              @click="isDeleteDialogOpen = true"
            >
              Delete Account
            </button>
          </div>
        </div>
      </section>
    </div>

    <ImageCropDialog
      v-if="pendingCrop"
      :file="pendingCrop.file"
      :title="pendingCrop.title"
      :output-width="pendingCrop.width"
      :output-height="pendingCrop.height"
      @confirm="handleCropConfirm"
      @cancel="pendingCrop = null"
    />

    <BaseModal
      :open="isProfileModalOpen"
      title="Edit Profile"
      size="lg"
      @update:open="closeProfileModal"
    >
      <form class="form" data-test="profile-form" @submit.prevent="handleSaveProfile">
        <div class="field">
          <label class="label" for="display-name">DISPLAY NAME</label>
          <input
            id="display-name"
            v-model="displayName"
            type="text"
            :maxlength="MAX_DISPLAY_NAME_LENGTH"
            :disabled="isSavingProfile"
            :aria-invalid="Boolean(profileError)"
          />
        </div>

        <div class="field">
          <label class="label">BIO</label>
          <RichTextEditor
            v-model="bio"
            type="profile"
            :show-title="false"
            :enable-post-tags="false"
            placeholder="Tell others a bit about yourself..."
            :disabled="isSavingProfile"
          />
        </div>

        <p v-if="profileError" class="msg error" role="alert">{{ profileError }}</p>

        <div class="modal-actions">
          <button type="button" class="btn" :disabled="isSavingProfile" @click="closeProfileModal(false)">Cancel</button>
          <button type="submit" class="btn p" :disabled="isSavingProfile">
            {{ isSavingProfile ? 'Saving...' : 'Save Profile' }}
          </button>
        </div>
      </form>
    </BaseModal>

    <BaseModal
      :open="isEmailModalOpen"
      title="Change Email"
      max-width="440px"
      @update:open="closeEmailModal"
    >
      <form class="form" data-test="email-form" @submit.prevent="handleUpdateEmail">
        <div class="field">
          <label class="label" for="new-email">NEW EMAIL ADDRESS</label>
          <input
            id="new-email"
            v-model="emailInput"
            type="email"
            maxlength="50"
            :disabled="isUpdatingEmail"
            placeholder="you@example.com"
          />
        </div>

        <p v-if="emailError" class="msg error" role="alert">{{ emailError }}</p>

        <div class="modal-actions">
          <button type="button" class="btn" :disabled="isUpdatingEmail" @click="closeEmailModal(false)">Cancel</button>
          <button type="submit" class="btn p" :disabled="isUpdatingEmail">
            {{ isUpdatingEmail ? 'Updating...' : 'Update Email' }}
          </button>
        </div>
      </form>
    </BaseModal>

    <BaseModal
      :open="isPasswordModalOpen"
      title="Change Password"
      max-width="440px"
      @update:open="closePasswordModal"
    >
      <form class="form" data-test="password-form" @submit.prevent="handleUpdatePassword">
        <div class="field">
          <label class="label" for="current-password">CURRENT PASSWORD</label>
          <input
            id="current-password"
            v-model="currentPassword"
            type="password"
            :disabled="isUpdatingPassword"
            placeholder="Enter current password"
          />
        </div>
        <div class="field">
          <label class="label" for="new-password">NEW PASSWORD</label>
          <input
            id="new-password"
            v-model="newPassword"
            type="password"
            :disabled="isUpdatingPassword"
            placeholder="Minimum 8 characters"
          />
        </div>
        <div class="field">
          <label class="label" for="confirm-password">CONFIRM NEW PASSWORD</label>
          <input
            id="confirm-password"
            v-model="confirmPassword"
            type="password"
            :disabled="isUpdatingPassword"
            placeholder="Re-enter new password"
          />
        </div>

        <p v-if="passwordError" class="msg error" role="alert">{{ passwordError }}</p>

        <div class="modal-actions">
          <button type="button" class="btn" :disabled="isUpdatingPassword" @click="closePasswordModal(false)">Cancel</button>
          <button type="submit" class="btn p" :disabled="isUpdatingPassword">
            {{ isUpdatingPassword ? 'Updating...' : 'Update Password' }}
          </button>
        </div>
      </form>
    </BaseModal>

    <BaseModal
      :open="isDeleteDialogOpen"
      title="Deactivate account?"
      max-width="440px"
      @update:open="closeDeleteDialog"
    >
      <p class="modal-copy">
        This deactivates your DevClimb Nexus account, clears your public profile, and signs you out.
      </p>
      <p v-if="deactivateError" class="msg error modal-error" role="alert">{{ deactivateError }}</p>
      <div class="modal-actions">
        <button type="button" class="btn" :disabled="isDeactivating" @click="closeDeleteDialog(false)">Cancel</button>
        <button
          type="button"
          class="btn delete"
          data-test="confirm-delete-btn"
          :disabled="isDeactivating"
          @click="handleConfirmDelete"
        >
          {{ isDeactivating ? 'Deactivating...' : 'Confirm Delete' }}
        </button>
      </div>
    </BaseModal>
  </main>
</template>

<style scoped>
.page {
  max-width: 960px;
  margin: 0 auto;
  padding: var(--s-5) var(--s-5) 96px;
}

.page-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--s-4);
  flex-wrap: wrap;
  margin-bottom: var(--s-5);
}

.eyebrow {
  margin-bottom: var(--s-1);
  font: 500 var(--t-xs) / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

h1 {
  font: 600 26px / 1.2 var(--f-head);
  letter-spacing: -0.025em;
}

.retry-actions {
  margin-top: var(--s-3);
}

.sections {
  display: grid;
  gap: var(--s-6);
}

.panel {
  display: grid;
  gap: var(--s-4);
}

.panel-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--s-4);
  flex-wrap: wrap;
}

.panel-head h2 {
  font: 600 20px / 1.3 var(--f-head);
  letter-spacing: -0.02em;
}

.panel-head p {
  margin-top: 2px;
  font-size: var(--t-sm);
  color: var(--tx2);
}

.card {
  padding: var(--s-5);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.card.divide {
  padding: 0;
}

.card.divide > * + * {
  border-top: 1px solid var(--line);
}

.profile-media-block {
  padding: var(--s-5);
}

.media-editor {
  margin-bottom: 0;
}

.banner-box {
  position: relative;
  height: 140px;
  display: flex;
  align-items: flex-start;
  justify-content: flex-end;
  padding: var(--s-3);
  background-color: var(--bg);
  background-image:
    radial-gradient(color-mix(in srgb, var(--ac) 18%, transparent) 1px, transparent 1px),
    linear-gradient(to right, var(--line) 1px, transparent 1px),
    linear-gradient(to bottom, var(--line) 1px, transparent 1px);
  background-size: 24px 24px;
  background-position: center;
  background-repeat: repeat;
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  overflow: hidden;
}

.banner-box[style] {
  background-size: cover;
  background-repeat: no-repeat;
}

.banner-actions {
  display: flex;
  gap: var(--s-2);
}

.file-input {
  display: none;
}

.avatar-row {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: flex-end;
  gap: var(--s-4);
  margin-top: -36px;
  padding: 0 var(--s-4);
}

.avatar-frame {
  padding: 3px;
  background: var(--s1);
  border-radius: 999px;
  border: 1px solid var(--line2);
  line-height: 0;
}

.avatar-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--s-1);
}

.hint {
  font-size: var(--t-xs);
  color: var(--tx2);
}

.media-msg {
  margin-top: var(--s-3);
}

.profile-summary-row {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: var(--s-4);
  flex-wrap: wrap;
  padding: var(--s-5);
}

.profile-summary {
  display: grid;
  gap: var(--s-4);
  max-width: 64ch;
}

.summary-value {
  margin-top: var(--s-1);
  font: 500 var(--t-md) / 1.4 var(--f-head);
  color: var(--tx);
}

.summary-bio {
  margin-top: var(--s-1);
  font-size: var(--t-sm);
  line-height: 1.55;
  color: var(--tx2);
}

.form {
  display: grid;
  gap: var(--s-4);
}

.field {
  display: grid;
  gap: var(--s-2);
  width: 100%;
  min-width: 0;
}

.label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
}

.label {
  font: 500 var(--t-xs) / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
}

.counter {
  font: 500 var(--t-xs) / 1.2 var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx2);
}

input[type='text'],
input[type='email'],
input[type='password'],
textarea {
  width: 100%;
  padding: var(--s-2) var(--s-3);
  font: 400 var(--t-sm) / 1.5 var(--f-head);
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-sm);
  transition: border-color 0.15s var(--ease), box-shadow 0.15s var(--ease);
}

input[type='text'],
input[type='email'],
input[type='password'] {
  height: 36px;
}

textarea {
  resize: vertical;
}

input:focus,
textarea:focus {
  outline: none;
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
}

.security-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-4);
  flex-wrap: wrap;
}

.card.divide > .security-row,
.card.divide > .security-block {
  padding: var(--s-5);
}

.value-row {
  display: flex;
  align-items: center;
  gap: var(--s-2);
  flex-wrap: wrap;
  margin-top: var(--s-1);
}

.mono-data {
  font: 500 var(--t-sm) / 1.4 var(--f-mono);
  color: var(--tx);
}

.mono-data.muted {
  color: var(--tx2);
  margin-top: var(--s-1);
}

.theme-card-wrap {
  padding: var(--s-5);
}

.theme-cards {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--s-4);
}

.theme-card {
  display: grid;
  gap: var(--s-3);
  padding: var(--s-3);
  text-align: left;
  background: var(--bg);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  transition: border-color 0.18s var(--ease), box-shadow 0.18s var(--ease);
}

.theme-card:hover {
  border-color: var(--tx2);
}

.theme-card.active {
  border-color: var(--ac);
  box-shadow: 0 0 0 2px var(--ac-soft);
}

.theme-preview {
  display: grid;
  gap: 8px;
  padding: 10px;
  border-radius: var(--r-sm);
  border: 1px solid;
}

.theme-preview--light {
  --tp-bg: #f9f9f8;
  --tp-s1: #ffffff;
  --tp-s2: #f1f1ef;
  --tp-line: rgba(20, 20, 20, 0.08);
  --tp-tx: #1f1f1e;
  --tp-tx2: #66665f;
  --tp-ac: #2554e8;
  --tp-ac-soft: rgba(37, 84, 232, 0.1);
  background: var(--tp-bg);
  border-color: var(--tp-line);
}

.theme-preview--dark {
  --tp-bg: #0d0d0c;
  --tp-s1: #151514;
  --tp-s2: #1c1c1a;
  --tp-line: rgba(255, 255, 255, 0.07);
  --tp-tx: #ecebe6;
  --tp-tx2: #9c9b93;
  --tp-ac: #6f93ff;
  --tp-ac-soft: rgba(111, 147, 255, 0.14);
  background: var(--tp-bg);
  border-color: var(--tp-line);
}

.tp-nav {
  display: flex;
  align-items: center;
  gap: 6px;
}

.tp-dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--tp-ac);
}

.tp-pill {
  margin-left: auto;
  width: 24px;
  height: 8px;
  border-radius: 999px;
  background: var(--tp-s2);
}

.tp-surface {
  display: grid;
  gap: 6px;
  padding: 8px;
  background: var(--tp-s1);
  border: 1px solid var(--tp-line);
  border-radius: 6px;
}

.tp-bar {
  height: 6px;
  width: 82%;
  border-radius: 999px;
  background: var(--tp-tx2);
  opacity: 0.55;
}

.tp-bar--title {
  width: 54%;
  height: 8px;
  background: var(--tp-tx);
  opacity: 0.9;
}

.tp-bar--short {
  width: 34%;
}

.tp-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 2px;
}

.tp-chip {
  width: 34px;
  height: 12px;
  border-radius: 4px;
  background: var(--tp-ac-soft);
}

.tp-btn {
  width: 28px;
  height: 12px;
  border-radius: 4px;
  background: var(--tp-ac);
}

.theme-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-2);
}

.theme-card-title {
  font: 600 var(--t-sm) / 1.2 var(--f-head);
  color: var(--tx);
}

.theme-card-state {
  font: 500 var(--t-xs) / 1 var(--f-mono);
  color: var(--tx2);
}

.theme-card.active .theme-card-state {
  color: var(--ac);
}

@media (max-width: 600px) {
  .theme-cards {
    grid-template-columns: 1fr;
  }
}

.badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 var(--s-2);
  font: 500 var(--t-xs) / 1 var(--f-mono);
  letter-spacing: 0.04em;
  border-radius: 999px;
  border: 1px solid var(--line2);
  background: var(--s2);
  color: var(--tx2);
}

.badge.ok {
  color: var(--ok);
  background: color-mix(in srgb, var(--ok) 12%, transparent);
  border-color: color-mix(in srgb, var(--ok) 30%, transparent);
}

.badge.warn {
  color: var(--warn);
  background: color-mix(in srgb, var(--warn) 12%, transparent);
  border-color: color-mix(in srgb, var(--warn) 30%, transparent);
}

.badge.muted {
  color: var(--tx2);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--s-4);
  padding: var(--s-5);
}

.stat-box {
  padding: var(--s-3) var(--s-4);
  background: var(--bg);
  border: 1px solid var(--line);
  border-radius: var(--r-sm);
}

.stat-value {
  margin-top: var(--s-1);
  font: 500 var(--t-sm) / 1.4 var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx);
}

.table-wrap {
  width: 100%;
  overflow-x: auto;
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
  border-bottom: 1px solid var(--line);
  vertical-align: middle;
}

.table tbody tr:last-child td {
  border-bottom: 0;
}

.table th {
  font: 500 var(--t-xs) / 1.2 var(--f-mono);
  letter-spacing: 0.06em;
  text-transform: uppercase;
  color: var(--tx2);
  background: var(--s2);
  white-space: nowrap;
}

.reason-cell {
  min-width: 220px;
  color: var(--tx);
}

.mono-cell {
  font: 400 var(--t-xs) / 1.4 var(--f-mono);
  font-variant-numeric: tabular-nums;
  color: var(--tx2);
  white-space: nowrap;
}

.empty {
  padding: var(--s-6) var(--s-4);
  text-align: center;
  color: var(--tx2);
}

.danger-zone {
  border-color: var(--bad);
}

.bad-title {
  color: var(--bad);
}

.danger-row {
  display: flex;
  gap: var(--s-5);
  align-items: center;
  justify-content: space-between;
}

.danger-row h3 {
  font: 600 var(--t-md) var(--f-head);
  color: var(--bad);
}

.danger-row p {
  max-width: 52ch;
  margin-top: var(--s-1);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.btn.sm {
  height: 32px;
  padding: 0 var(--s-3);
  border-radius: var(--r-sm);
}

.btn.ghost {
  background: color-mix(in srgb, var(--bg) 80%, transparent);
  border: 1px solid var(--line2);
}

.btn.delete {
  color: var(--bad);
  background: transparent;
  border: 1px solid color-mix(in srgb, var(--bad) 50%, transparent);
}

.btn.delete:hover:not(:disabled) {
  background: color-mix(in srgb, var(--bad) 10%, transparent);
}

.msg {
  font-size: var(--t-sm);
}

.msg.ok {
  color: var(--ok);
}

.msg.error {
  color: var(--bad);
}

.row-msg {
  padding: var(--s-3) var(--s-5);
}

.modal-copy {
  font-size: var(--t-sm);
  color: var(--tx2);
}

.modal-error {
  margin-top: var(--s-3);
}

.modal-actions {
  display: flex;
  justify-content: flex-end;
  gap: var(--s-2);
  margin-top: var(--s-5);
}

@media (max-width: 820px) {
  .stats-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .danger-row {
    flex-direction: column;
    align-items: flex-start;
  }
}

.loading-skeleton {
  display: grid;
  gap: var(--s-4);
}
</style>
