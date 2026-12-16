<script setup>
import { useRouter } from 'vue-router'
import { auth } from '../../../config/firebase'
import { useAuthStore } from '../../../stores/authStore'
import AppLogo from '../../../components/common/AppLogo.vue'
import ThemeToggle from '../../../components/common/ThemeToggle.vue'

const authStore = useAuthStore()
const router = useRouter()

async function handleLogout() {
  await authStore.logout()
  router.push('/login')
}
</script>

<template>
  <!-- Tài khoản bị khóa không dùng được tìm kiếm, thông báo hay các trang khác nên chỉ còn logo và nút đăng xuất. -->
  <nav class="navbar">
    <div class="navbar-inner">
      <AppLogo />
      <div class="actions push">
        <ThemeToggle />
        <span class="member-name hide-on-phone">{{ auth.currentUser?.email }}</span>
        <button class="btn" type="button" @click="handleLogout">Log out</button>
      </div>
    </div>
  </nav>
</template>

<style scoped src="../../../components/layouts/navbar.css"></style>

<style scoped>
.push {
  margin-left: auto;
}
</style>
