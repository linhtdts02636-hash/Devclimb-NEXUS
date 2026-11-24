<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import Avatar from '../../components/common/Avatar.vue'
import GuestNavbar from '../../components/layouts/guest/GuestNavbar.vue'
import UserNavbar from '../../components/layouts/user/UserNavbar.vue'
import { describeApiError } from '../../config/apiClient'
import EditProfileModal from '../../features/profile/components/EditProfileModal.vue'
import { fetchUserProfile } from '../../features/profile/profileApi'
import { useAuthStore } from '../../stores/authStore'

const route = useRoute()
const authStore = useAuthStore()

// Trang profile là route công khai nên không còn authGuard khởi tạo phiên giúp.
authStore.initialize()

const profile = ref(null)
const isLoading = ref(true)
const errorMessage = ref('')
const editOpen = ref(false)
let requestId = 0

const isSignedIn = computed(() => authStore.status === 'authenticated')
const isAuthResolved = computed(() => authStore.status !== 'unknown')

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

async function loadProfile() {
  const currentRequest = ++requestId
  const id = userId.value
  errorMessage.value = ''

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
  editOpen.value = false
}

watch(() => route.params.id, loadProfile, { immediate: true })
</script>

<template>
  <UserNavbar v-if="isSignedIn" />
  <GuestNavbar v-else />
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
          <button v-else-if="isAuthResolved" type="button" class="btn p">Follow</button>
        </div>

        <h1 class="name">{{ profile.name }}</h1>
        <p v-if="profile.bio" class="bio">{{ profile.bio }}</p>
        <p v-if="joinedLabel" class="joined">{{ joinedLabel }}</p>
        <p class="counts">
          <span><b>{{ profile.followingCount }}</b> Following</span>
          <span><b>{{ profile.followersCount }}</b> Followers</span>
        </p>
      </div>
    </article>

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
  max-width: 720px;
  margin: 0 auto;
  padding: var(--s-6) var(--s-5) var(--s-8);
}

.card {
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r-lg);
}

.banner {
  height: clamp(140px, 26vw, 220px);
  background: var(--s2);
}

.banner--empty {
  background: linear-gradient(120deg, var(--ac-soft), var(--s2) 55%, var(--s3));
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
  font: 600 24px / 1.2 var(--f-head);
  letter-spacing: -0.02em;
  overflow-wrap: anywhere;
}

.bio {
  margin-top: var(--s-2);
  color: var(--tx);
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

.joined {
  margin-top: var(--s-3);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.counts {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-4);
  margin-top: var(--s-2);
  font-size: var(--t-sm);
  color: var(--tx2);
}

.counts b {
  font: 500 var(--t-sm) var(--f-mono);
  color: var(--tx);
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
}
</style>
