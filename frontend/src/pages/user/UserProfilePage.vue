<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import Avatar from '../../components/common/Avatar.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import EditProfileModal from '../../features/user/components/EditProfileModal.vue'
import { fetchUserProfile } from '../../features/user/userApi'
import { useAuthStore } from '../../stores/authStore'

const PROFILE_TABS = [
  { id: 'overview', label: 'Overview' },
  { id: 'puzzles', label: 'Puzzles' },
  { id: 'contests', label: 'Contests' },
  { id: 'posts', label: 'Posts' },
]

const route = useRoute()
const authStore = useAuthStore()

const profile = ref(null)
const isLoading = ref(true)
const errorMessage = ref('')
const editOpen = ref(false)
const activeTab = ref('overview')
let requestId = 0

const userId = computed(() => {
  const value = Number(route.params.id)
  return Number.isInteger(value) && value > 0 ? value : null
})

const isOwnProfile = computed(
  () => Boolean(profile.value) && Number(authStore.profile?.id) === Number(profile.value.id),
)

const joinedLabel = computed(() => {
  const value = profile.value?.joinedAt
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return `Joined ${date.toLocaleDateString('en-US', { month: 'long', year: 'numeric', timeZone: 'UTC' })}`
})

const puzzlesSolvedCount = computed(() => Number(profile.value?.puzzlesSolvedCount ?? 0))
const contestsEnteredCount = computed(() => Number(profile.value?.contestsEnteredCount ?? 0))
const currentTab = computed(
  () => PROFILE_TABS.find((tab) => tab.id === activeTab.value) ?? PROFILE_TABS[0],
)

async function loadProfile() {
  const currentRequest = ++requestId
  const id = userId.value
  errorMessage.value = ''
  activeTab.value = 'overview'

  if (id === null) {
    profile.value = null
    isLoading.value = false
    errorMessage.value = 'This user does not exist.'
    return
  }

  isLoading.value = true
  try {
    const loadedProfile = await fetchUserProfile(id)
    if (currentRequest === requestId) profile.value = loadedProfile
  } catch (error) {
    if (currentRequest === requestId) {
      profile.value = null
      errorMessage.value = describeApiError(error).message
    }
  } finally {
    if (currentRequest === requestId) isLoading.value = false
  }
}

function handleProfileSaved(savedProfile) {
  profile.value = savedProfile
  if (authStore.profile && Number(authStore.profile.id) === Number(savedProfile.id)) {
    authStore.profile = {
      ...authStore.profile,
      name: savedProfile.name,
      imageUrl: savedProfile.imageUrl,
    }
  }
  editOpen.value = false
}

watch(() => route.params.id, loadProfile, { immediate: true })
</script>

<template>
  <UserNavbar />
  <main class="page">
    <p v-if="isLoading" class="state" aria-busy="true">Loading profile…</p>

    <p v-else-if="errorMessage" class="state state--error" role="alert">{{ errorMessage }}</p>

    <article v-else-if="profile" class="card">
      <div class="banner" :class="{ 'banner--empty': !profile.bannerUrl }">
        <img v-if="profile.bannerUrl" :src="profile.bannerUrl" alt="" />
      </div>

      <div class="body">
        <div class="head">
          <span class="avatar-frame">
            <Avatar
              :src="profile.imageUrl"
              :name="profile.name"
              :size="96"
              type="user"
              :show-name="false"
              :clickable="false"
            />
          </span>

          <button v-if="isOwnProfile" type="button" class="btn" @click="editOpen = true">
            Edit Profile
          </button>
          <button v-else type="button" class="btn p">Follow</button>
        </div>

        <h1 class="name">{{ profile.name }}</h1>
        <p v-if="profile.bio" class="bio">{{ profile.bio }}</p>
        <div class="meta-row">
          <span v-if="joinedLabel" class="meta-item">
            <svg class="ic" viewBox="0 0 24 24" aria-hidden="true">
              <rect x="3" y="4" width="18" height="17" rx="2" />
              <path d="M8 2v4M16 2v4M3 9h18" />
            </svg>
            {{ joinedLabel }}
          </span>
          <span class="meta-item">
            <svg class="ic" viewBox="0 0 24 24" aria-hidden="true">
              <circle cx="12" cy="12" r="9" />
              <path d="m8.5 12 2.4 2.4 4.6-4.8" />
            </svg>
            <b>{{ puzzlesSolvedCount }}</b> Puzzles Solved
          </span>
          <span class="meta-item">
            <svg class="ic" viewBox="0 0 24 24" aria-hidden="true">
              <path d="M8 21h8M12 17v4M7 4h10v5a5 5 0 0 1-10 0zM7 6H4v1a3 3 0 0 0 3 3M17 6h3v1a3 3 0 0 1-3 3" />
            </svg>
            <b>{{ contestsEnteredCount }}</b> Contests Entered
          </span>
        </div>
        <p class="counts">
          <span><b>{{ profile.followingCount }}</b> Following</span>
          <span><b>{{ profile.followersCount }}</b> Followers</span>
        </p>
      </div>

      <nav class="tabs" role="tablist" aria-label="Profile sections">
        <button
          v-for="tab in PROFILE_TABS"
          :key="tab.id"
          type="button"
          role="tab"
          :aria-selected="activeTab === tab.id"
          @click="activeTab = tab.id"
        >
          {{ tab.label }}
        </button>
      </nav>
    </article>

    <section
      v-if="profile"
      class="tab-panel"
      role="tabpanel"
      :aria-label="currentTab.label"
    >
      <div class="panel-card">
        <h2 class="panel-title">{{ currentTab.label }}</h2>
        <p class="panel-empty">No {{ currentTab.label.toLowerCase() }} to display yet.</p>
      </div>
    </section>

    <EditProfileModal
      v-if="isOwnProfile"
      v-model:open="editOpen"
      :profile="profile"
      @saved="handleProfileSaved"
    />
  </main>
</template>

<style scoped>
.page {
  max-width: 1080px;
  margin: 0 auto;
  padding: var(--s-5) var(--s-5) var(--s-8);
}

.card {
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
}

.banner {
  height: clamp(140px, 22vw, 200px);
  background: var(--s2);
}

.banner--empty {
  background: linear-gradient(135deg, var(--ac-soft), transparent 60%), var(--s2);
}

.banner img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.body {
  padding: 0 var(--s-5) var(--s-5);
}

.head {
  display: flex;
  gap: var(--s-4);
  align-items: flex-end;
  justify-content: space-between;
  margin-top: -52px;
  margin-bottom: var(--s-3);
}

.avatar-frame {
  display: inline-flex;
  padding: 4px;
  background: var(--s1);
  border-radius: 50%;
  box-shadow: 0 0 0 1px var(--line2);
}

.name {
  font: 500 24px / 1.2 var(--f-head);
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}

.bio {
  margin-top: var(--s-2);
  color: var(--tx);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.meta-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--s-4);
  margin-top: var(--s-3);
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.meta-item b {
  font-weight: 500;
  color: var(--tx);
}

.ic {
  width: 14px;
  height: 14px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.75;
  stroke-linecap: round;
  stroke-linejoin: round;
  flex: none;
}

.counts {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-4);
  margin-top: var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.counts b {
  font: 500 var(--t-sm) var(--f-mono);
  color: var(--tx);
}

.tabs {
  display: flex;
  gap: var(--s-1);
  padding: 0 var(--s-5);
  border-top: 1px solid var(--line);
  overflow-x: auto;
}

.tabs button {
  height: 44px;
  padding: 0 var(--s-4);
  font-size: var(--t-sm);
  color: var(--tx2);
  border-bottom: 2px solid transparent;
  white-space: nowrap;
  transition: color 0.15s var(--ease), border-color 0.15s var(--ease);
}

.tabs button:hover {
  color: var(--tx);
}

.tabs button[aria-selected='true'] {
  color: var(--tx);
  border-bottom-color: var(--ac);
}

.tab-panel {
  margin-top: var(--s-5);
}

.panel-card {
  padding: var(--s-5);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.panel-title {
  font: 500 var(--t-md) / 1.3 var(--f-head);
  letter-spacing: -0.01em;
}

.panel-empty {
  margin-top: var(--s-2);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.state {
  padding: var(--s-7) var(--s-5);
  text-align: center;
  color: var(--tx2);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.state--error {
  color: var(--bad);
}

@media (max-width: 560px) {
  .page {
    padding: var(--s-4) var(--s-3) var(--s-7);
  }

  .banner {
    height: 140px;
  }

  .head {
    margin-top: -44px;
  }

  .body {
    padding: 0 var(--s-4) var(--s-4);
  }

  .tabs {
    padding: 0 var(--s-3);
  }
}
</style>
