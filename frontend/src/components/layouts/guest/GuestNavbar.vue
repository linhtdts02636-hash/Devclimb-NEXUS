<script setup>
import { useRoute } from 'vue-router'
import AppLogo from '../../common/AppLogo.vue'
import AnnouncementRibbon from '../../../features/announcement/components/AnnouncementRibbon.vue'

const route = useRoute()
</script>

<template>
  <nav class="navbar">
    <div class="navbar-inner">
      <AppLogo />
      <div class="actions">
        <!-- Đang ở trang đăng nhập thì không cần nút dẫn tới chính trang này. -->
        <RouterLink v-if="route.path !== '/login'" class="btn p" to="/login">Get started</RouterLink>
      </div>
    </div>
  </nav>
  <AnnouncementRibbon />
</template>

<style scoped src="../navbar.css"></style>
<style scoped>
.actions {
  margin-left: auto;
}
</style>
