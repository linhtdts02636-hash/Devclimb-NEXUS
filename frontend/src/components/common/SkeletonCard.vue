<script setup>
// Khung xương (shimmer) dùng chung cho mọi trạng thái đang tải: danh sách, trang chi tiết, bảng và thông báo.
defineProps({
  // Chiều cao tuỳ chỉnh (ví dụ '64px'); bỏ trống thì dùng chiều cao thẻ mặc định.
  height: { type: String, default: '' },
  // Bản gọn chỉ có vùng shimmer, không có chân thẻ; dùng cho dòng, hàng bảng và mục danh sách.
  plain: { type: Boolean, default: false },
  // Có nhãn thì khung xương được đọc là trạng thái "đang tải" cho trình đọc màn hình; không có thì bị ẩn hoàn toàn.
  label: { type: String, default: '' },
})
</script>

<template>
  <div
    class="skeleton-card"
    :class="{ 'is-plain': plain }"
    :style="height ? { height } : undefined"
    :role="label ? 'status' : undefined"
    :aria-busy="label ? 'true' : undefined"
    :aria-hidden="label ? undefined : 'true'"
  >
    <span v-if="label" class="skeleton-label">{{ label }}</span>
    <div class="skeleton-hero" aria-hidden="true"></div>
    <div v-if="!plain" class="skeleton-foot" aria-hidden="true"></div>
  </div>
</template>

<style scoped>
.skeleton-card {
  position: relative;
  display: flex;
  flex-direction: column;
  height: 195px;
  overflow: hidden;
  background: var(--s1);
  border: 1px solid var(--line2);
  border-radius: var(--r);
}

.skeleton-hero {
  flex: 1;
  background: linear-gradient(90deg, var(--s2) 25%, var(--s3) 50%, var(--s2) 75%);
  background-size: 200% 100%;
  animation: shimmer 1.5s infinite;
}

.skeleton-foot {
  height: 48px;
  background: var(--s1);
  border-top: 1px solid var(--line);
}

.skeleton-label {
  position: absolute;
  width: 1px;
  height: 1px;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
}

@keyframes shimmer {
  0% {
    background-position: 200% 0;
  }
  100% {
    background-position: -200% 0;
  }
}

@media (prefers-reduced-motion: reduce) {
  .skeleton-hero {
    animation: none;
  }
}
</style>
