<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import ImageUploadField from '../../../components/common/ImageUploadField.vue'
import { describeApiError } from '../../../config/apiClient'
import { uploadImage } from '../../../config/uploadApi'
import { updateMyProfile } from '../userApi'

const props = defineProps({
  open: { type: Boolean, default: false },
  profile: { type: Object, required: true },
})

const emit = defineEmits(['update:open', 'saved'])

const MAXIMUM_NAME_LENGTH = 50
const MAXIMUM_BIO_LENGTH = 160

const name = ref('')
const bio = ref('')
const imageUrl = ref('')
const bannerUrl = ref('')
const imageFile = ref(null)
const bannerFile = ref(null)
const imageUploaded = ref(false)
const bannerUploaded = ref(false)
const imagePreviewUrl = ref('')
const bannerPreviewUrl = ref('')
const nameError = ref('')
const formError = ref('')
const isSaving = ref(false)

const bioLength = computed(() => bio.value.length)

function clearPreview(preview) {
  if (preview.value) {
    URL.revokeObjectURL(preview.value)
    preview.value = ''
  }
}

function resetForm() {
  clearPreview(imagePreviewUrl)
  clearPreview(bannerPreviewUrl)
  name.value = props.profile.name ?? ''
  bio.value = props.profile.bio ?? ''
  imageUrl.value = props.profile.imageUrl ?? ''
  bannerUrl.value = props.profile.bannerUrl ?? ''
  imageFile.value = null
  bannerFile.value = null
  imageUploaded.value = false
  bannerUploaded.value = false
  nameError.value = ''
  formError.value = ''
  isSaving.value = false
}

function handleAvatarFile(file) {
  imageFile.value = file
  imageUploaded.value = false
  formError.value = ''
  if (!file) {
    clearPreview(imagePreviewUrl)
    imageUrl.value = ''
    return
  }
  clearPreview(imagePreviewUrl)
  imagePreviewUrl.value = URL.createObjectURL(file)
  imageUrl.value = imagePreviewUrl.value
}

function handleBannerFile(file) {
  bannerFile.value = file
  bannerUploaded.value = false
  formError.value = ''
  if (!file) {
    clearPreview(bannerPreviewUrl)
    bannerUrl.value = ''
    return
  }
  clearPreview(bannerPreviewUrl)
  bannerPreviewUrl.value = URL.createObjectURL(file)
  bannerUrl.value = bannerPreviewUrl.value
}

// Profile không có nút Remove, nhưng vẫn xử lý nếu field phát tín hiệu xoá ảnh.
function handleImageUrlChange(value) {
  if (value === imageUrl.value) return
  clearPreview(imagePreviewUrl)
  imageFile.value = null
  imageUploaded.value = false
  imageUrl.value = value
}

function handleBannerUrlChange(value) {
  if (value === bannerUrl.value) return
  clearPreview(bannerPreviewUrl)
  bannerFile.value = null
  bannerUploaded.value = false
  bannerUrl.value = value
}

function validate() {
  nameError.value = ''
  formError.value = ''
  const trimmedName = name.value.trim()
  if (!trimmedName) {
    nameError.value = 'Enter your name.'
    return false
  }
  if (trimmedName.length > MAXIMUM_NAME_LENGTH) {
    nameError.value = `Your name can be at most ${MAXIMUM_NAME_LENGTH} characters.`
    return false
  }
  if (bioLength.value > MAXIMUM_BIO_LENGTH) {
    formError.value = `Your bio can be at most ${MAXIMUM_BIO_LENGTH} characters.`
    return false
  }
  return true
}

async function save() {
  if (isSaving.value || !validate()) return

  isSaving.value = true
  try {
    let nextImageUrl = imageUrl.value
    if (imageFile.value && !imageUploaded.value) {
      nextImageUrl = await uploadImage('AVATAR', imageFile.value)
      imageUrl.value = nextImageUrl
      imageUploaded.value = true
      clearPreview(imagePreviewUrl)
    }

    let nextBannerUrl = bannerUrl.value
    if (bannerFile.value && !bannerUploaded.value) {
      nextBannerUrl = await uploadImage('USER_BANNER', bannerFile.value)
      bannerUrl.value = nextBannerUrl
      bannerUploaded.value = true
      clearPreview(bannerPreviewUrl)
    }

    const savedProfile = await updateMyProfile({
      name: name.value.trim(),
      bio: bio.value,
      imageUrl: nextImageUrl,
      bannerUrl: nextBannerUrl,
    })
    emit('saved', savedProfile)
  } catch (error) {
    formError.value = describeApiError(error).message
  } finally {
    isSaving.value = false
  }
}

function requestClose() {
  if (isSaving.value) return
  emit('update:open', false)
}

watch(
  () => props.open,
  (open) => {
    if (open) resetForm()
    else {
      clearPreview(imagePreviewUrl)
      clearPreview(bannerPreviewUrl)
    }
  },
)

onBeforeUnmount(() => {
  clearPreview(imagePreviewUrl)
  clearPreview(bannerPreviewUrl)
})
</script>

<template>
  <BaseModal
    :open="open"
    title="Edit profile"
    close-label="Close"
    :close-on-backdrop="!isSaving"
    :close-disabled="isSaving"
    @update:open="requestClose"
  >
    <form id="edit-profile-form" class="profile-form" novalidate @submit.prevent="save">
      <div class="field">
        <label for="profile-name">Name</label>
        <input
          id="profile-name"
          v-model="name"
          data-autofocus
          type="text"
          autocomplete="name"
          maxlength="50"
          :disabled="isSaving"
          :aria-invalid="nameError ? 'true' : undefined"
          :aria-describedby="nameError ? 'profile-name-error' : undefined"
          @input="nameError = ''"
        />
        <p v-if="nameError" id="profile-name-error" class="field-error" role="alert">{{ nameError }}</p>
      </div>

      <div class="field">
        <label for="profile-bio">Bio</label>
        <textarea
          id="profile-bio"
          v-model="bio"
          rows="4"
          maxlength="160"
          :disabled="isSaving"
          @input="formError = ''"
        ></textarea>
        <p class="counter">{{ bioLength }} / {{ MAXIMUM_BIO_LENGTH }}</p>
      </div>

      <ImageUploadField
        :model-value="imageUrl"
        label="Avatar"
        purpose="AVATAR"
        defer
        :removable="false"
        :disabled="isSaving"
        @update:model-value="handleImageUrlChange"
        @update:file="handleAvatarFile"
      />

      <ImageUploadField
        :model-value="bannerUrl"
        label="Banner"
        purpose="USER_BANNER"
        defer
        :removable="false"
        :disabled="isSaving"
        @update:model-value="handleBannerUrlChange"
        @update:file="handleBannerFile"
      />

      <p v-if="formError" class="form-error" role="alert">{{ formError }}</p>
    </form>

    <template #footer>
      <button type="button" class="btn" :disabled="isSaving" @click="requestClose">Cancel</button>
      <button type="submit" form="edit-profile-form" class="btn p" :disabled="isSaving" :aria-busy="isSaving">
        <span v-if="isSaving" class="spinner" aria-hidden="true"></span>
        {{ isSaving ? 'Saving…' : 'Save' }}
      </button>
    </template>
  </BaseModal>
</template>

<style scoped>
.profile-form {
  display: grid;
  gap: var(--s-5);
}

.field {
  display: grid;
  gap: var(--s-2);
}

label {
  font-size: var(--t-sm);
  font-weight: 500;
}

input,
textarea {
  width: 100%;
  padding: var(--s-3);
  font: inherit;
  color: var(--tx);
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: 10px;
  transition: border-color 0.2s var(--ease), box-shadow 0.2s var(--ease);
}

input {
  height: 40px;
}

textarea {
  min-height: 96px;
  resize: vertical;
}

input:focus-visible,
textarea:focus-visible {
  border-color: var(--ac);
  box-shadow: 0 0 0 3px var(--ac-soft);
  outline: none;
}

input[aria-invalid='true'] {
  border-color: var(--bad);
}

.counter {
  font: 400 var(--t-xs) var(--f-mono);
  color: var(--tx2);
  text-align: right;
}

.field-error,
.form-error {
  font-size: var(--t-sm);
  color: var(--bad);
}

.form-error {
  padding: var(--s-3);
  background: var(--s2);
  border-radius: var(--r-sm);
}
</style>
