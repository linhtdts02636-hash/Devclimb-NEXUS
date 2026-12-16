import { defineStore } from 'pinia'
import { ref } from 'vue'
import { onAuthStateChanged } from 'firebase/auth'
import { auth } from '../config/firebase'
import { createSession } from '../features/auth/authApi'
import { requiresEmailVerification, signOutCurrentUser } from '../features/auth/authService'
import { FAVORITE_COMMUNITIES_KEY, RECENT_COMMUNITIES_KEY } from '../features/community/storageKeys'

function isAccountDisabled(error) {
  return error?.response?.status === 403 && error?.response?.data?.code === 'ACCOUNT_DISABLED'
}

// Bảo trì trả 503 cho người dùng thường: phiên Firebase vẫn hợp lệ nên không phải đăng xuất thật.
function isMaintenanceError(error) {
  return error?.response?.status === 503 && error.response.data?.code === 'MAINTENANCE_MODE'
}

function isClientError(error) {
  const statusCode = error?.response?.status
  return statusCode >= 400 && statusCode < 500
}

export const useAuthStore = defineStore('auth', () => {
  // Trạng thái: 'unknown' | 'signedOut' | 'needsEmailVerification' | 'authenticated' | 'banned'
  const status = ref('unknown')
  const profile = ref(null)
  const pendingVerificationEmail = ref('')
  let initialization = null

  function forgetBrowserCommunityLists() {
    try {
      localStorage.removeItem(RECENT_COMMUNITIES_KEY)
      localStorage.removeItem(FAVORITE_COMMUNITIES_KEY)
    } catch {
      // Trình duyệt chặn lưu trữ (chế độ riêng tư): chưa lưu gì nên không thể lộ sang tài khoản kế tiếp.
    }
  }

  function markSignedOut({ keepCommunityLists = false } = {}) {
    if (!keepCommunityLists) forgetBrowserCommunityLists()
    profile.value = null
    pendingVerificationEmail.value = ''
    status.value = 'signedOut'
  }

  async function resolveSession() {
    const firebaseUser = auth.currentUser
    if (!firebaseUser) {
      markSignedOut()
      return
    }

    if (requiresEmailVerification(firebaseUser)) {
      profile.value = null
      pendingVerificationEmail.value = firebaseUser.email
      status.value = 'needsEmailVerification'
      return
    }

    try {
      profile.value = await createSession()
      pendingVerificationEmail.value = ''
      status.value = 'authenticated'
    } catch (error) {
      // Tài khoản bị khóa vẫn giữ phiên Firebase để vào trang kháng cáo; router chỉ cho phép trang đó.
      if (isAccountDisabled(error)) {
        profile.value = null
        pendingVerificationEmail.value = ''
        status.value = 'banned'
        return
      }
      // Phiên bị từ chối (tài khoản bị khóa, token không hợp lệ) thì không được để lại phiên đăng nhập Firebase.
      if (isClientError(error)) {
        await signOutCurrentUser()
      }
      markSignedOut({ keepCommunityLists: isMaintenanceError(error) })
      throw error
    }
  }

  function initialize() {
    initialization ??= new Promise((resolve) => {
      let isFirstCallback = true
      onAuthStateChanged(auth, async (firebaseUser) => {
        if (isFirstCallback) {
          isFirstCallback = false
          await resolveSession().catch(() => {})
          resolve()
        } else if (!firebaseUser) {
          markSignedOut()
        }
      })
    })
    return initialization
  }

  async function confirmEmailVerified() {
    const firebaseUser = auth.currentUser
    await firebaseUser.reload()
    if (requiresEmailVerification(firebaseUser)) {
      return false
    }
    // Backend đọc email_verified từ token, nên phải thay token đang được lưu cache.
    await firebaseUser.getIdToken(true)
    await resolveSession()
    return true
  }

  async function logout() {
    await signOutCurrentUser()
    markSignedOut()
  }

  return { status, profile, pendingVerificationEmail, initialize, resolveSession, confirmEmailVerified, logout }
})
