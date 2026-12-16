<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import CommunitySidebar from '../../features/community/components/CommunitySidebar.vue'

defineProps({
  links: { type: Array, required: true },
  showCommunities: { type: Boolean, default: false },
})

const route = useRoute()
const isOpen = ref(false)
const rootElement = ref(null)

function closeMenu() {
  isOpen.value = false
}

// Icon trong nút bị thay bằng phần tử khác ngay khi bấm nên event.target đã rời DOM; phải dùng composedPath thay vì contains.
function closeOnOutsideClick(event) {
  if (rootElement.value && !event.composedPath().includes(rootElement.value)) closeMenu()
}

function closeOnEscape(event) {
  if (event.key === 'Escape') closeMenu()
}

watch(() => route.fullPath, closeMenu)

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
  <div ref="rootElement" class="mobile-nav">
    <button
      class="mobile-nav__button btn"
      type="button"
      aria-label="Open menu"
      aria-controls="mobile-nav-panel"
      :aria-expanded="isOpen"
      data-test="mobile-nav-button"
      @click="isOpen = !isOpen"
    >
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true">
        <template v-if="isOpen"><path d="M6 6l12 12M18 6L6 18" /></template>
        <template v-else><path d="M4 7h16M4 12h16M4 17h16" /></template>
      </svg>
    </button>

    <div v-if="isOpen" id="mobile-nav-panel" class="mobile-nav__panel" data-test="mobile-nav-panel">
      <nav aria-label="Main">
        <ul class="mobile-nav__links">
          <li v-for="link in links" :key="link.label">
            <RouterLink :to="link.to" @click="closeMenu">{{ link.label }}</RouterLink>
          </li>
        </ul>
      </nav>
      <CommunitySidebar v-if="showCommunities" class="mobile-nav__communities" />
    </div>
  </div>
</template>

<style scoped>
.mobile-nav {
  display: none;
}

.mobile-nav__button {
  width: 40px;
  height: 40px;
  padding: 0;
  justify-content: center;
}

.mobile-nav__panel {
  position: absolute;
  top: 100%;
  left: 0;
  right: 0;
  z-index: 50;
  max-height: calc(100vh - 68px);
  overflow-y: auto;
  padding: var(--s-3) var(--s-4) var(--s-5);
  background: var(--bg);
  border-bottom: 1px solid var(--line2);
  box-shadow: var(--sh-card);
}

.mobile-nav__links {
  display: grid;
  margin: 0 0 var(--s-3);
  padding: 0;
  list-style: none;
}

.mobile-nav__links a {
  display: block;
  padding: var(--s-3) var(--s-2);
  border-radius: var(--r-sm);
  font-size: var(--t-md);
  color: var(--tx2);
}

.mobile-nav__links a:hover,
.mobile-nav__links a.router-link-active {
  color: var(--tx);
  background: var(--s2);
}

.mobile-nav__communities {
  padding-top: var(--s-3);
  border-top: 1px solid var(--line);
}

/* Cùng ngưỡng với .links trong navbar.css và với lúc thanh bên trái bị ẩn: thanh liên kết ẩn thì nút này hiện. */
@media (max-width: 1100px) {
  .mobile-nav {
    display: block;
  }
}
</style>
