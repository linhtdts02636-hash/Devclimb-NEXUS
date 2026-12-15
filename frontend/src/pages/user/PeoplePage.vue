<script setup>
import SkeletonCard from '../../components/common/SkeletonCard.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import Avatar from '../../components/common/Avatar.vue'
import SiteFooter from '../../components/layouts/SiteFooter.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { searchUsers } from '../../features/user/userApi'

const RESULT_LIMIT = 20

const route = useRoute()
const query = computed(() => (typeof route.query.q === 'string' ? route.query.q.trim() : ''))

const people = ref([])
const isLoading = ref(false)
const errorMessage = ref('')

let requestNumber = 0

async function load() {
  const currentRequest = ++requestNumber
  errorMessage.value = ''
  if (!query.value) {
    people.value = []
    return
  }
  isLoading.value = true
  try {
    const result = await searchUsers(query.value, RESULT_LIMIT)
    if (currentRequest === requestNumber) people.value = result
  } catch {
    if (currentRequest === requestNumber) errorMessage.value = 'Could not search people. Try again.'
  } finally {
    if (currentRequest === requestNumber) isLoading.value = false
  }
}

watch(() => route.fullPath, () => {
  if (route.path === '/people') load()
})
onMounted(load)
</script>

<template>
  <div class="page">
    <UserNavbar />
    <main class="content">
      <h1>People <span v-if="query" class="query">“{{ query }}”</span></h1>

      <p v-if="!query" class="state">Type a name in the search bar and choose “in People”.</p>
      <p v-else-if="errorMessage" class="state error" role="alert">{{ errorMessage }}</p>
      <div v-else-if="isLoading" class="loading-skeleton">
        <SkeletonCard v-for="placeholder in 4" :key="placeholder" height="72px" plain :label="placeholder === 1 ? 'Searching people' : ''" />
      </div>
      <p v-else-if="!people.length" class="state">No person matches.</p>

      <ul v-else class="list">
        <li v-for="person in people" :key="person.id">
          <RouterLink class="person" :to="`/user/${person.id}`">
            <Avatar :src="person.imageUrl" :name="person.name" :size="40" :show-name="false" :clickable="false" />
            <span class="name">{{ person.name }}</span>
          </RouterLink>
        </li>
      </ul>
    </main>
    <SiteFooter />
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  min-height: 100svh;
  background: var(--bg);
}

.content {
  flex: 1;
  width: 100%;
  max-width: 720px;
  padding: var(--s-5) var(--s-4) var(--s-8);
  margin-inline: auto;
}

h1 {
  margin-bottom: var(--s-4);
  font: 600 var(--t-lg) var(--f-head);
}

.query {
  margin-left: var(--s-2);
  font: 400 var(--t-sm) var(--f-mono);
  color: var(--tx2);
}

.list {
  display: grid;
  gap: var(--s-2);
  margin: 0;
  padding: 0;
  list-style: none;
}

.person {
  display: flex;
  gap: var(--s-3);
  align-items: center;
  padding: var(--s-3);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
  transition: border-color 0.2s var(--ease);
}

.person:hover {
  border-color: var(--ac);
}

.name {
  min-width: 0;
  overflow: hidden;
  font-weight: 500;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.state {
  padding: var(--s-7) var(--s-4);
  color: var(--tx2);
  text-align: center;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.state.error {
  color: var(--bad);
}

.loading-skeleton {
  display: grid;
  gap: var(--s-4);
}
</style>
