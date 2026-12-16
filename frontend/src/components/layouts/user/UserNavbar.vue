<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../../stores/authStore'
import AppLogo from '../../common/AppLogo.vue'
import UserMenu from './UserMenu.vue'
import { activeWarningCount, forgetActiveWarnings, loadActiveWarningCount } from '../../../features/appeal/activeWarnings'
import AdminNavButton from '../../../features/admin/components/AdminNavButton.vue'
import NotificationBell from '../../../features/notification/components/NotificationBell.vue'
import NotificationToast from '../../../features/notification/components/NotificationToast.vue'
import { useNotificationStore } from '../../../features/notification/notificationStore'
import AnnouncementRibbon from '../../../features/announcement/components/AnnouncementRibbon.vue'
import NavSearch from '../NavSearch.vue'
import MobileNavMenu from '../MobileNavMenu.vue'

const mobileLinks = [
  { label: 'Puzzles', to: '/puzzles' },
  { label: 'Contests', to: '/contests' },
  { label: 'Communities', to: '/explore/communities' },
  { label: 'Announcements', to: '/announcements' },
]

const authStore = useAuthStore()
const router = useRouter()
const notificationStore = useNotificationStore()

onMounted(loadActiveWarningCount)

async function handleLogout() {
  notificationStore.disconnect()
  forgetActiveWarnings()
  await authStore.logout()
  router.push('/login')
}
</script>

<template>
  <nav class="navbar">
    <div class="navbar-inner">
      <AppLogo />
      <NavSearch />
      <ul class="links">
        <li><RouterLink :to="{ path: '/puzzles' }">Puzzles</RouterLink></li>
        <li><RouterLink to="/contests">Contests</RouterLink></li>
        <li><RouterLink to="/explore/communities">Communities</RouterLink></li>
        <li><RouterLink to="/announcements">Announcements</RouterLink></li>
      </ul>
      <div class="actions">
        <!-- Chỉ hiện khi đang có cảnh cáo còn hiệu lực, để người dùng biết còn đường kháng cáo. -->
        <RouterLink v-if="activeWarningCount > 0" class="btn warnings-link" to="/appeal"><span class="hide-on-phone">Warnings</span> <span class="warnings-count">{{ activeWarningCount }}</span></RouterLink>
        <!-- Chỉ mở luồng thông báo khi đã đăng nhập: lúc đăng xuất trên trang kháng cáo, navbar này mount trong tích tắc và sẽ gọi API khi đã mất phiên (401). -->
        <NotificationBell v-if="authStore.status === 'authenticated'" />
        <AdminNavButton v-if="authStore.profile?.admin === true" />
        <UserMenu v-if="authStore.profile" :profile="authStore.profile" @logout="handleLogout" />
        <MobileNavMenu :links="mobileLinks" show-communities />
      </div>
    </div>
    <NotificationToast />
  </nav>
  <AnnouncementRibbon />
</template>

<style scoped src="../navbar.css"></style>
