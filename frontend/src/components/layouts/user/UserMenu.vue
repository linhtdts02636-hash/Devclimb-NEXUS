<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import Avatar from '../../common/Avatar.vue'

defineProps({
  profile: { type: Object, required: true },
})
const emit = defineEmits(['logout'])

const isOpen = ref(false)
const rootElement = ref(null)

function toggleMenu() {
  isOpen.value = !isOpen.value
}

function closeMenu() {
  isOpen.value = false
}

function handleLogout() {
  closeMenu()
  emit('logout')
}

function closeOnOutsideClick(event) {
  if (rootElement.value && !rootElement.value.contains(event.target)) closeMenu()
}

function closeOnEscape(event) {
  if (event.key === 'Escape') closeMenu()
}

onMounted(() => {
  document.addEventListener('click', closeOnOutsideClick)
  document.addEventListener('keydown', closeOnEscape)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', closeOnOutsideClick)
  document.removeEventListener('keydown', closeOnEscape)
})
</script>

<template>
  <div ref="rootElement" class="user-menu">
    <!-- Avatar nằm trong nút nên tắt điều hướng của chính avatar, nếu không bấm sẽ nhảy sang trang profile thay vì mở menu. -->
    <button
      class="user-menu-trigger"
      type="button"
      aria-haspopup="menu"
      :aria-expanded="isOpen"
      aria-label="Open account menu"
      data-test="user-menu-trigger"
      @click.stop="toggleMenu"
    >
      <Avatar type="user" :src="profile.imageUrl" :name="profile.name" :size="32" :show-name="false" :clickable="false" :admin="profile.admin === true" />
    </button>
    <div v-show="isOpen" class="user-menu-panel" role="menu" data-test="user-menu-panel">
      <p class="user-menu-name">{{ profile.name }}</p>
      <RouterLink role="menuitem" :to="`/user/${profile.id}`" @click="closeMenu"><svg class="menu-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="8" r="4" /><path d="M4 21a8 8 0 0 1 16 0" /></svg>Profile</RouterLink>
      <RouterLink role="menuitem" to="/settings" @click="closeMenu"><svg class="menu-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><line x1="4" y1="7" x2="20" y2="7" /><line x1="4" y1="17" x2="20" y2="17" /><circle cx="9" cy="7" r="2.5" fill="var(--s1)" /><circle cx="15" cy="17" r="2.5" fill="var(--s1)" /></svg>Settings</RouterLink>
      <button class="user-menu-danger" role="menuitem" type="button" data-test="user-menu-logout" @click="handleLogout"><svg class="menu-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><path d="M16 17l5-5-5-5M21 12H9" /></svg>Log out</button>
    </div>
  </div>
</template>

<style scoped>
.user-menu {
  position: relative;
  flex-shrink: 0;
}

.user-menu-trigger {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  padding: 0;
  background: none;
  border: 1px solid transparent;
  border-radius: 999px;
  cursor: pointer;
}

.user-menu-trigger:hover,
.user-menu-trigger[aria-expanded='true'] {
  border-color: var(--line2);
}

.user-menu-panel {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 50;
  display: grid;
  min-width: 200px;
  padding: var(--s-1);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
}

.user-menu-name {
  max-width: 240px;
  margin: 0;
  padding: var(--s-2) var(--s-3);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font: 500 var(--t-sm) var(--f-head);
  color: var(--tx);
  border-bottom: 1px solid var(--line);
}

.user-menu-panel a,
.user-menu-panel button {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  min-height: 36px;
  padding: 0 var(--s-3);
  font: 400 var(--t-sm) var(--f-head);
  color: var(--tx2);
  text-align: left;
  background: none;
  border: 0;
  border-radius: var(--r-sm);
  cursor: pointer;
}

.user-menu-panel a:hover,
.user-menu-panel button:hover {
  color: var(--tx);
  background: var(--s2);
}

.user-menu-panel .menu-icon {
  flex: none;
  width: 16px;
  height: 16px;
}

.user-menu-panel .user-menu-danger:hover {
  color: var(--bad);
}
</style>
