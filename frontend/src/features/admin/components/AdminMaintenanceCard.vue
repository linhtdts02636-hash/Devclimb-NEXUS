<script setup>
import { onMounted, ref } from 'vue'
import BaseModal from '../../../components/common/BaseModal.vue'
import { describeApiError } from '../../../config/apiClient'
import { maintenanceApi } from '../maintenanceApi'

const enabled = ref(false)
const isLoading = ref(true)
const isSaving = ref(false)
const isConfirmOpen = ref(false)
const errorMessage = ref('')

async function load() {
  errorMessage.value = ''
  try {
    enabled.value = await maintenanceApi.get()
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    isLoading.value = false
  }
}

async function save(nextEnabled) {
  isSaving.value = true
  errorMessage.value = ''
  try {
    enabled.value = await maintenanceApi.set(nextEnabled)
    isConfirmOpen.value = false
  } catch (error) {
    errorMessage.value = describeApiError(error).message
  } finally {
    isSaving.value = false
  }
}

// Bật thì hỏi xác nhận vì người dùng thường bị khoá ngay; tắt thì áp dụng luôn.
function toggle() {
  if (enabled.value) {
    save(false)
  } else {
    isConfirmOpen.value = true
  }
}

onMounted(load)
</script>

<template>
  <section class="maintenance-card" :class="{ on: enabled }" aria-labelledby="maintenance-title">
    <div class="copy">
      <h2 id="maintenance-title">Maintenance mode</h2>
      <p v-if="isLoading" class="status">Checking current status…</p>
      <p v-else class="status" role="status">
        {{ enabled
          ? 'On. Only admins can use DevClimb right now.'
          : 'Off. Everyone can use DevClimb.' }}
      </p>
      <p v-if="errorMessage" class="error" role="alert">{{ errorMessage }}</p>
    </div>
    <button
      type="button"
      class="switch"
      role="switch"
      aria-label="Maintenance mode"
      :aria-checked="enabled"
      :disabled="isLoading || isSaving"
      @click="toggle"
    >
      <span class="track" aria-hidden="true"></span>
      {{ enabled ? 'On' : 'Off' }}
    </button>

    <BaseModal
      :open="isConfirmOpen"
      size="sm"
      title="Turn on maintenance mode"
      :close-disabled="isSaving"
      @close="isConfirmOpen = false"
    >
      <p class="confirm-copy">
        Regular users will not be able to use the site until you turn this off. Admins keep full access.
      </p>
      <p v-if="errorMessage" class="error" role="alert">{{ errorMessage }}</p>
      <template #footer>
        <button type="button" class="btn" :disabled="isSaving" @click="isConfirmOpen = false">Cancel</button>
        <button type="button" class="btn p" :disabled="isSaving" @click="save(true)">
          {{ isSaving ? 'Turning on…' : 'Turn on' }}
        </button>
      </template>
    </BaseModal>
  </section>
</template>

<style scoped>
.maintenance-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--s-4);
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.maintenance-card.on {
  border-color: var(--bad);
}

.copy {
  display: grid;
  gap: var(--s-1);
  min-width: 0;
}

h2 {
  font: 500 var(--t-md) var(--f-head);
  color: var(--tx);
}

.status {
  font-size: var(--t-sm);
  color: var(--tx2);
}

.error {
  font-size: var(--t-xs);
  color: var(--bad);
}

.confirm-copy {
  color: var(--tx2);
  font-size: var(--t-sm);
  line-height: 1.6;
}

.switch {
  display: flex;
  flex: none;
  align-items: center;
  gap: var(--s-2);
  height: 32px;
  font: 500 var(--t-xs) var(--f-head);
  color: var(--tx2);
}

.switch:disabled {
  opacity: 0.6;
}

.track {
  position: relative;
  width: 36px;
  height: 20px;
  border-radius: 10px;
  background: var(--s3);
  transition: background 0.2s var(--ease);
}

.track::after {
  content: '';
  position: absolute;
  top: 2px;
  left: 2px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: var(--tx);
  transition: transform 0.2s var(--ease);
}

.switch[aria-checked='true'] .track {
  background: var(--bad);
}

.switch[aria-checked='true'] .track::after {
  transform: translateX(16px);
  background: #fff;
}

@media (max-width: 640px) {
  .maintenance-card {
    align-items: flex-start;
  }
}
</style>
