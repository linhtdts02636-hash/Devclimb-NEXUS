<script setup>
import { useRouter } from 'vue-router'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import NotificationList from '../../features/notification/components/NotificationList.vue'
import { destinationOf } from '../../features/notification/notificationDisplay'
import { useNotificationStore } from '../../features/notification/notificationStore'

const notificationStore = useNotificationStore()
const router = useRouter()

async function openNotification(notification) {
  notificationStore.markRead(notification)
  const destination = destinationOf(notification)
  if (destination) await router.push(destination)
}
</script>

<template>
  <UserNavbar />
  <main class="page">
    <section class="panel">
      <NotificationList @open="openNotification">
        <template #title><h1>Notifications</h1></template>
      </NotificationList>
    </section>
  </main>
</template>

<style scoped>
.page {
  max-width: 720px;
  margin: 0 auto;
  padding: var(--s-6) var(--s-4);
}

.panel {
  display: flex;
  flex-direction: column;
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

h1 {
  font-size: var(--t-lg);
  font-weight: 600;
}
</style>
