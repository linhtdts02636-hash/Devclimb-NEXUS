<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { describeApiError } from '../../../config/apiClient'

// Chờ người dùng ngừng bấm rồi mới gửi, để bấm liên tục chỉ tốn một request (giống nút reaction).
const SEND_DELAY_MS = 300

const props = defineProps({
  // Hàm trả về trạng thái đang nhận thông báo (boolean).
  load: { type: Function, required: true },
  // Hàm nhận boolean muốn đặt và trả về trạng thái mới.
  save: { type: Function, required: true },
  label: { type: String, required: true },
  // Đổi giá trị này (ví dụ id người dùng) để tải lại trạng thái.
  watchKey: { type: [String, Number], default: '' },
})

// confirmed: lần cuối server xác nhận. desired: điều người dùng đang chọn, hiện ngay trên màn hình.
const confirmed = ref(false)
const desired = ref(false)
const inFlight = ref(false)
const errorMessage = ref('')
let sendTimer = null

async function refresh() {
  try {
    confirmed.value = await props.load()
  } catch {
    confirmed.value = false
  }
  desired.value = confirmed.value
}

// Mỗi lúc chỉ có một request bay; xong thì gửi tiếp nếu người dùng đã đổi ý, nên request không bao giờ sai thứ tự.
async function flush() {
  sendTimer = null
  if (inFlight.value || desired.value === confirmed.value) return
  inFlight.value = true
  try {
    confirmed.value = await props.save(desired.value)
  } catch (error) {
    desired.value = confirmed.value
    errorMessage.value = describeApiError(error).message
  } finally {
    inFlight.value = false
  }
  if (desired.value !== confirmed.value) flush()
}

function toggle() {
  desired.value = !desired.value
  errorMessage.value = ''
  window.clearTimeout(sendTimer)
  sendTimer = window.setTimeout(flush, SEND_DELAY_MS)
}

onMounted(refresh)
watch(() => props.watchKey, refresh)
// Rời trang khi còn lựa chọn chưa gửi thì gửi luôn, để không mất thao tác vừa bấm.
onBeforeUnmount(() => {
  if (sendTimer !== null) {
    window.clearTimeout(sendTimer)
    flush()
  }
})
</script>

<template>
  <span class="wrap">
    <button
      type="button"
      class="btn bell"
      :aria-pressed="desired"
      :aria-label="`${label}: ${desired ? 'on' : 'off'}`"
      :title="label"
      @click="toggle"
    >
      <svg viewBox="0 0 24 24" aria-hidden="true" :class="{ on: desired }">
        <path d="M6 9a6 6 0 1 1 12 0c0 6 2.5 7.5 2.5 7.5h-17S6 15 6 9z" />
        <path d="M10 20a2 2 0 0 0 4 0" />
      </svg>
    </button>
    <span v-if="errorMessage" class="error" role="alert">{{ errorMessage }}</span>
  </span>
</template>

<style scoped>
.wrap {
  display: inline-flex;
  align-items: center;
  gap: var(--s-2);
}

.bell {
  display: grid;
  place-items: center;
  width: 36px;
  padding: 0;
}

svg {
  width: 17px;
  height: 17px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

svg.on {
  fill: currentColor;
  transform-origin: 50% 3px;
  animation: ring 0.7s var(--ease);
}

@keyframes ring {
  0% { transform: rotate(0); }
  15% { transform: rotate(16deg); }
  30% { transform: rotate(-13deg); }
  45% { transform: rotate(9deg); }
  60% { transform: rotate(-6deg); }
  75% { transform: rotate(3deg); }
  100% { transform: rotate(0); }
}

@media (prefers-reduced-motion: reduce) {
  svg.on {
    animation: none;
  }
}

.bell[aria-pressed='true'] {
  color: var(--ac);
}

.error {
  font-size: var(--t-xs);
  color: var(--bad);
}
</style>
