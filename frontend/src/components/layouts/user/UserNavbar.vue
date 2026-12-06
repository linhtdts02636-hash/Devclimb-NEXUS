<script setup>
import { useRouter } from 'vue-router'
import { useAuthStore } from '../../../stores/authStore'
import AppLogo from '../../common/AppLogo.vue'
import ThemeToggle from '../../common/ThemeToggle.vue'
import NotificationBell from '../../../features/notification/components/NotificationBell.vue'
import NotificationToast from '../../../features/notification/components/NotificationToast.vue'
import { useNotificationStore } from '../../../features/notification/notificationStore'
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
        <li><RouterLink :to="{ path: '/', hash: '#compete' }">Compete</RouterLink></li>
        <li><RouterLink to="/communities">Communities</RouterLink></li>
      </ul>
      <div class="actions">
        <NotificationBell />
        <ThemeToggle />
        <span class="member-name hide-on-phone">{{ authStore.profile?.name }}</span>
        <button class="btn" type="button" @click="handleLogout">Log out</button>
      </div>
    </div>
  </nav>
</template>

<style scoped src="../navbar.css"></style>
