<script setup>
// Huy hiệu quản trị viên hệ thống kiểu tích xanh của Twitter: chỉ có biểu tượng, đặt cạnh tên người dùng.
</script>

<template>
  <span class="admin-badge" role="img" aria-label="System administrator" title="System administrator" data-test="admin-badge">
    <svg viewBox="0 0 24 24" aria-hidden="true">
      <path
        class="seal"
        d="M22.25 12c0-1.43-.88-2.67-2.19-3.34.46-1.39.2-2.9-.81-3.91s-2.52-1.27-3.91-.81c-.66-1.31-1.91-2.19-3.34-2.19s-2.67.88-3.33 2.19c-1.4-.46-2.91-.2-3.92.81s-1.26 2.52-.8 3.91c-1.31.67-2.2 1.91-2.2 3.34s.89 2.67 2.2 3.34c-.46 1.39-.21 2.9.8 3.91s2.52 1.26 3.91.81c.67 1.31 1.91 2.19 3.34 2.19s2.68-.88 3.34-2.19c1.39.45 2.9.2 3.91-.81s1.27-2.52.81-3.91c1.31-.67 2.19-1.91 2.19-3.34z"
      />
      <path class="tick" d="m8.2 12.4 2.6 2.6 5-5.4" />
    </svg>
  </span>
</template>

<style scoped>
.admin-badge {
  display: inline-flex;
  align-items: center;
  margin-left: 4px;
  color: var(--ac);
  vertical-align: middle;
}

.admin-badge svg {
  width: 1.15em;
  height: 1.15em;
  min-width: 16px;
  min-height: 16px;
}

.seal {
  fill: currentColor;
}

.tick {
  fill: none;
  stroke: var(--bg);
  stroke-width: 2.4;
  stroke-linecap: round;
  stroke-linejoin: round;
}
</style>
