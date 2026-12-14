<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../../stores/authStore'
import AppLogo from '../../common/AppLogo.vue'
import Avatar from '../../common/Avatar.vue'
import ThemeToggle from '../../common/ThemeToggle.vue'
import NotificationBell from '../../../features/notification/components/NotificationBell.vue'
import NotificationToast from '../../../features/notification/components/NotificationToast.vue'
import { useNotificationStore } from '../../../features/notification/notificationStore'
import AnnouncementRibbon from '../../../features/announcement/components/AnnouncementRibbon.vue'
import NavSearch from '../NavSearch.vue'

const authStore = useAuthStore()
const router = useRouter()
const notificationStore = useNotificationStore()

async function handleLogout() {
  notificationStore.disconnect()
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
        <li><RouterLink to="/explore/communities">Explore communities</RouterLink></li>
        <li><RouterLink to="/announcements">Announcements</RouterLink></li>
      </ul>
      <div class="actions">
        <NotificationBell />
        <ThemeToggle />
        <Avatar
          v-if="authStore.profile"
          type="user"
          :src="authStore.profile.imageUrl"
          :name="authStore.profile.name"
          :user-id="authStore.profile.id"
          :size="28"
          :show-name="false"
        />
        <span class="member-name hide-on-phone">{{ authStore.profile?.name }}</span>
        <button class="btn" type="button" @click="handleLogout">Log out</button>
      </div>
    </div>
    <NotificationToast />
  </nav>
  <AnnouncementRibbon />
</template>

<style scoped src="../navbar.css"></style>
