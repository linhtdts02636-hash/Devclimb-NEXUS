<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import SubscribeBellButton from '../../notification/components/SubscribeBellButton.vue'
import { fetchCommunitySubscription, setCommunitySubscription } from '../../notification/notificationApi'

defineProps({
  community: { type: Object, required: true },
  busy: { type: Boolean, default: false },
  activeTab: { type: String, default: 'posts' },
})

const emit = defineEmits(['join', 'leave', 'create', 'report'])

const openMenu = ref('')
const rootElement = ref(null)

function toggleMenu(menuName) {
  openMenu.value = openMenu.value === menuName ? '' : menuName
}

function closeMenuOnOutsideClick(event) {
  if (!rootElement.value?.contains(event.target)) openMenu.value = ''
}

function closeMenuOnEscape(event) {
  if (event.key === 'Escape') openMenu.value = ''
}

const currentAddress = () => window.location.href

async function copyToClipboard(text) {
  try {
    await navigator.clipboard.writeText(text)
  } catch {
    // Trình duyệt chặn clipboard (ví dụ trang không phải HTTPS) thì bỏ qua, người dùng tự copy từ thanh địa chỉ.
  }
  openMenu.value = ''
}

onMounted(() => {
  document.addEventListener('click', closeMenuOnOutsideClick)
  document.addEventListener('keydown', closeMenuOnEscape)
})
onBeforeUnmount(() => {
  document.removeEventListener('click', closeMenuOnOutsideClick)
  document.removeEventListener('keydown', closeMenuOnEscape)
})
</script>

<template>
  <div ref="rootElement" class="actions">
    <RouterLink
      v-if="community.membership?.permissions?.includes('CREATE_PUZZLES') && activeTab === 'puzzles'"
      class="btn p"
      :to="`/community/${community.name}/puzzles/new`"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>Create puzzle
    </RouterLink>
    <RouterLink
      v-else-if="community.membership?.permissions?.includes('RUN_CONTESTS') && activeTab === 'contests'"
      class="btn p"
      :to="`/community/${community.name}/contests/new`"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>Create contest
    </RouterLink>
    <span v-else-if="community.membership?.isBanned" class="pill static" title="You cannot join or post here">Banned</span>
    <button v-else-if="!community.membership?.isMember && community.isPublic" type="button" class="btn p" :disabled="busy" @click="emit('join')">Join</button>

    <SubscribeBellButton
      v-if="community.membership?.isMember"
      :load="() => fetchCommunitySubscription(community.name)"
      :save="(subscribed) => setCommunitySubscription(community.name, subscribed)"
      :watch-key="community.name"
      label="Notify me about new posts, puzzles and contests"
    />

    <div v-if="community.membership?.isMember && !community.membership?.isOwner" class="anchor">
      <button type="button" class="pill joined" aria-haspopup="menu" :aria-expanded="openMenu === 'joined'" @click.stop="toggleMenu('joined')">
        Joined
        <svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 9 6 6 6-6" /></svg>
      </button>
      <div v-show="openMenu === 'joined'" class="menu" role="menu">
        <button type="button" role="menuitem" class="danger" :disabled="busy" @click="emit('leave')"><svg class="menu-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" /><path d="M16 17l5-5-5-5M21 12H9" /></svg>Leave community</button>
      </div>
    </div>

    <div class="anchor">
      <button type="button" class="pill icon" aria-haspopup="menu" :aria-expanded="openMenu === 'more'" aria-label="More options" @click.stop="toggleMenu('more')">
        <svg viewBox="0 0 24 24" aria-hidden="true"><circle cx="5" cy="12" r="1.2" /><circle cx="12" cy="12" r="1.2" /><circle cx="19" cy="12" r="1.2" /></svg>
      </button>
      <div v-show="openMenu === 'more'" class="menu" role="menu">
        <RouterLink v-if="community.membership?.isOwner" role="menuitem" :to="`/community/${community.name}/settings`" @click="openMenu = ''"><svg class="menu-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></svg>Settings</RouterLink>
        <button type="button" role="menuitem" @click="copyToClipboard(currentAddress())"><svg class="menu-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7" /><path d="M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7" /></svg>Copy link</button>
        <button v-if="!community.membership?.isOwner" type="button" role="menuitem" class="danger" @click="openMenu = ''; emit('report')"><svg class="menu-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 21V4M5 4h11l-2 4 2 4H5" /></svg>Report community</button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.actions {
  display: flex;
  gap: var(--s-2);
  align-items: center;
  padding-bottom: var(--s-2);
}

.btn {
  height: 34px;
  padding: 0 var(--s-4);
  font-size: var(--t-sm);
}

svg {
  width: 16px;
  height: 16px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.pill {
  display: inline-flex;
  gap: var(--s-2);
  align-items: center;
  justify-content: center;
  height: 34px;
  padding: 0 var(--s-4);
  font-size: var(--t-sm);
  font-weight: 500;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.pill:hover:not(.static) {
  background: var(--s2);
}

.pill.static {
  color: var(--tx2);
}

.pill.icon {
  width: 34px;
  padding: 0;
}

.anchor {
  position: relative;
}

.menu {
  position: absolute;
  top: calc(100% + 6px);
  right: 0;
  z-index: 20;
  min-width: 200px;
  padding: var(--s-1);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  box-shadow: var(--sh-card);
}

.menu button,
.menu a {
  display: flex;
  gap: var(--s-2);
  width: 100%;
  height: 36px;
  padding: 0 var(--s-3);
  align-items: center;
  font-size: var(--t-sm);
  text-align: left;
  border-radius: var(--r-sm);
}

.menu button:hover,
.menu a:hover {
  background: var(--s2);
}

.menu .danger {
  color: var(--bad);
}

.menu .menu-icon {
  flex: none;
  width: 16px;
  height: 16px;
}
</style>
