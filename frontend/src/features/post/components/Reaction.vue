<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { describeApiError } from '../../../config/apiClient'
import { removePostReaction, setPostReaction } from '../postApi'

const REACTION_ERROR = 'Your reaction could not be saved. Try again.'
// Chờ người dùng ngừng bấm rồi mới gửi, để bấm liên tục chỉ tốn một request.
const SEND_DELAY_MS = 300

const props = defineProps({
  postId: {
    type: Number,
    required: true,
  },
  reaction: {
    type: Object,
    default: () => ({ upvotes: 0, downvotes: 0, myReaction: null }),
  },
})

// Optimistic UI: desired là lựa chọn đang hiển thị, confirmed là phản hồi cuối từ server.
// Timer gom các lần bấm trong 300ms thành một request để tránh tạo nhiều trạng thái trung gian.
// confirmed: lần cuối server xác nhận. desired: điều người dùng đang chọn, hiện ngay trên màn hình.
const confirmed = ref({ upvotes: 0, downvotes: 0, myReaction: null })
const desired = ref(null)
const inFlight = ref(false)
const error = ref('')
const errorDetail = ref('')
let sendTimer = null

function normalize(value) {
  return {
    upvotes: Number.isFinite(value?.upvotes) ? value.upvotes : 0,
    downvotes: Number.isFinite(value?.downvotes) ? value.downvotes : 0,
    myReaction: value?.myReaction === 'LIKE' || value?.myReaction === 'DISLIKE' ? value.myReaction : null,
  }
}

const isIdle = () => !inFlight.value && sendTimer === null

// Đang bấm dở thì không để dữ liệu từ cha ghi đè lựa chọn trên màn hình.
watch(
  () => props.reaction,
  (value) => {
    if (!isIdle()) return
    confirmed.value = normalize(value)
    desired.value = confirmed.value.myReaction
  },
  { immediate: true, deep: true },
)

// Số hiển thị suy ra từ số đã xác nhận cộng phần chênh do lựa chọn hiện tại, nên không bao giờ lệch dần.
function shownCount(kind, type) {
  const base = kind === 'up' ? confirmed.value.upvotes : confirmed.value.downvotes
  const delta = (desired.value === type ? 1 : 0) - (confirmed.value.myReaction === type ? 1 : 0)
  return Math.max(0, base + delta)
}
const upvotes = computed(() => shownCount('up', 'LIKE'))
const downvotes = computed(() => shownCount('down', 'DISLIKE'))
const upvoteActive = computed(() => desired.value === 'LIKE')
const downvoteActive = computed(() => desired.value === 'DISLIKE')

// Mỗi lúc chỉ có một request bay; xong thì gửi tiếp nếu người dùng đã đổi ý. Nhờ vậy request không bao giờ đến server sai thứ tự.
async function flush() {
  sendTimer = null
  if (inFlight.value || desired.value === confirmed.value.myReaction) return

  const sent = desired.value
  inFlight.value = true
  try {
    const summary = sent === null ? await removePostReaction(props.postId) : await setPostReaction(props.postId, sent)
    confirmed.value = normalize(summary)
  } catch (requestError) {
    // Quay về trạng thái server đã xác nhận rồi báo lỗi.
    desired.value = confirmed.value.myReaction
    error.value = REACTION_ERROR
    const detail = describeApiError(requestError).message
    errorDetail.value = detail && detail !== REACTION_ERROR ? detail : ''
  } finally {
    inFlight.value = false
  }
  if (desired.value !== confirmed.value.myReaction) flush()
}

function chooseReaction(type) {
  // Bấm lại đúng nút đang chọn nghĩa là bỏ reaction hiện tại.
  desired.value = desired.value === type ? null : type
  error.value = ''
  errorDetail.value = ''
  window.clearTimeout(sendTimer)
  sendTimer = window.setTimeout(flush, SEND_DELAY_MS)
}

// Rời trang khi còn lựa chọn chưa gửi thì gửi ngay, tránh mất lần bấm cuối.
onBeforeUnmount(() => {
  if (sendTimer === null) return
  window.clearTimeout(sendTimer)
  flush()
})
</script>

<template>
  <div class="reaction" :aria-busy="inFlight">
    <div class="reaction__buttons" role="group" aria-label="Post reaction">
      <button
        type="button"
        class="reaction__button reaction__button--up"
        :class="{ 'is-active': upvoteActive }"
        :aria-pressed="upvoteActive"
        :aria-label="`Upvote, ${upvotes} ${upvotes === 1 ? 'vote' : 'votes'}`"
        @click="chooseReaction('LIKE')"
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M7 10v10H4a1 1 0 0 1-1-1v-8a1 1 0 0 1 1-1z" />
          <path d="m7 10 4-7a2 2 0 0 1 2.8 1.9V9h4.4a2 2 0 0 1 2 2.4l-1.3 7A2 2 0 0 1 17 20H7z" />
        </svg>
        <span class="reaction__count">{{ upvotes }}</span>
      </button>

      <button
        type="button"
        class="reaction__button reaction__button--down"
        :class="{ 'is-active': downvoteActive }"
        :aria-pressed="downvoteActive"
        :aria-label="`Downvote, ${downvotes} ${downvotes === 1 ? 'vote' : 'votes'}`"
        @click="chooseReaction('DISLIKE')"
      >
        <svg viewBox="0 0 24 24" aria-hidden="true">
          <path d="M7 14V4H4a1 1 0 0 0-1 1v8a1 1 0 0 0 1 1z" />
          <path d="m7 14 4 7a2 2 0 0 0 2.8-1.9V15h4.4a2 2 0 0 0 2-2.4l-1.3-7A2 2 0 0 0 17 4H7z" />
        </svg>
        <span class="reaction__count">{{ downvotes }}</span>
      </button>
    </div>

    <p v-if="error" class="reaction__error" role="alert">
      {{ error }}
      <span v-if="errorDetail" class="reaction__error-detail">{{ errorDetail }}</span>
    </p>
  </div>
</template>

<style scoped>
/* Chỉ icon và số hiển thị; nhãn chữ nằm trong aria-label cho trình đọc màn hình. */
.reaction {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--s-2);
  min-width: 0;
  margin-top: var(--s-3);
}

.reaction__buttons {
  display: flex;
  flex-wrap: wrap;
  gap: var(--s-2);
  min-width: 0;
}

.reaction__button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  min-height: 34px;
  padding: 5px 10px;
  color: var(--tx2);
  font-size: var(--t-sm);
  font-weight: 500;
  background: var(--s2);
  border: 1px solid var(--line2);
  border-radius: 999px;
}

.reaction__button:hover:not(:disabled) {
  color: var(--tx);
  background: var(--s3);
}

.reaction__button:focus-visible {
  outline: 2px solid var(--ac);
  outline-offset: 2px;
}

.reaction__button:disabled {
  cursor: not-allowed;
  opacity: 0.58;
}

.reaction__button--up.is-active:not(:disabled) {
  color: var(--ac);
  background: var(--ac-soft);
  border-color: color-mix(in srgb, var(--ac) 40%, var(--line2));
}

.reaction__button--down.is-active:not(:disabled) {
  color: var(--bad);
  background: color-mix(in srgb, var(--bad) 10%, transparent);
  border-color: color-mix(in srgb, var(--bad) 40%, var(--line2));
}

.reaction__button svg {
  width: 15px;
  height: 15px;
  flex: 0 0 auto;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.reaction__count {
  min-width: 1ch;
  font-variant-numeric: tabular-nums;
}

.reaction__error {
  flex-basis: 100%;
  margin: 0;
  color: var(--bad);
  font-size: var(--t-xs);
  line-height: 1.45;
}

.reaction__error-detail {
  display: block;
  margin-top: 2px;
  color: color-mix(in srgb, var(--bad) 78%, var(--tx2));
}

@media (max-width: 360px) {
  .reaction__button {
    padding-inline: 8px;
  }
}
</style>
