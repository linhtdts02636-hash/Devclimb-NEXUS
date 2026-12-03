<script setup>
// Thanh thông báo ngắn (toast) hiển thị ở cạnh dưới màn hình, có thể kèm 1 nút hành động (ví dụ: Undo).
defineProps({
  visible: { type: Boolean, default: false },
  message: { type: String, default: '' },
  actionLabel: { type: String, default: '' },
})

const emit = defineEmits(['action'])
</script>

<template>
  <div class="toast" :class="{ on: visible }" role="status" aria-live="polite">
    <span>{{ message }}</span>
    <button v-if="actionLabel" type="button" @click="emit('action')">
      {{ actionLabel }}
    </button>
  </div>
</template>

<style scoped>
.toast {
  position: fixed;
  left: 50%;
  bottom: var(--s-5);
  transform: translate(-50%, 16px);
  opacity: 0;
  background: var(--tx);
  color: var(--bg);
  border-radius: 10px;
  padding: var(--s-3) var(--s-4);
  font-size: var(--t-sm);
  display: flex;
  align-items: center;
  gap: var(--s-3);
  box-shadow: var(--sh-pop, 0 10px 40px rgba(0, 0, 0, 0.18));
  transition: opacity 0.2s, transform 0.2s var(--ease);
  pointer-events: none;
  z-index: 60;
}

.toast.on {
  opacity: 1;
  transform: translate(-50%, 0);
  pointer-events: auto;
}

.toast button {
  color: inherit;
  text-decoration: underline;
  text-underline-offset: 3px;
  font-weight: 500;
}
</style>
