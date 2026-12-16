<script setup>
// Banner mặc định dùng chung khi cộng đồng chưa đặt ảnh: trang cộng đồng và thẻ ở trang khám phá cùng dùng hình này.
</script>

<template>
  <svg class="default-banner" viewBox="0 0 1200 176" preserveAspectRatio="none" aria-hidden="true">
    <path d="M0 176V124l160-52 140 42 180-72 200 84 150-42 190 62 180-32v62z" fill="var(--s3)" opacity=".55" />
    <path d="M0 176V146l200-42 160 32 220-62 180 72 170-32 270 52v10z" fill="var(--ac)" opacity=".16" />
  </svg>
</template>

<style scoped>
.default-banner {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
}
</style>
