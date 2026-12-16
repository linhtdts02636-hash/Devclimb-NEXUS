<script setup>
import { computed, ref, watch } from 'vue'
import AdminBadge from './AdminBadge.vue'

const props = defineProps({
  src: { type: String, default: '' },
  name: { type: String, default: '' },
  // Định danh profile: URL người dùng luôn dựa trên user_id, không dựa trên tên hiển thị.
  userId: { type: [Number, String], default: null },
  type: {
    type: String,
    default: 'community',
    validator: (value) => ['user', 'community'].includes(value),
  },
  size: { type: [Number, String], default: 28 },
  alt: { type: String, default: '' },
  showName: { type: Boolean, default: true },
  // Mặc định avatar người dùng tròn, avatar cộng đồng vuông; prop này cho phép ghi đè.
  round: { default: undefined },
  // Bật/tắt tính năng bấm điều hướng (mặc định bật khi có tên).
  clickable: { type: Boolean, default: true },
  // Đường dẫn tùy chỉnh nếu cần ghi đè đích đến.
  to: { type: [String, Object], default: null },
  // Quản trị viên hệ thống: hiện huy hiệu Admin ở góc dưới bên phải avatar.
  admin: { type: Boolean, default: false },
})

const failed = ref(false)

const imageSize = computed(() => (typeof props.size === 'number' ? `${props.size}px` : props.size))
// Huy hiệu bằng khoảng 40% đường kính avatar nhưng không nhỏ hơn 12px để còn đọc được.
const badgeSize = computed(() => {
  const pixels = typeof props.size === 'number' ? props.size : Number.parseFloat(props.size)
  return `${Math.max(12, Math.round((Number.isFinite(pixels) ? pixels : 28) * 0.4))}px`
})
const isRound = computed(() => (props.round === undefined ? props.type === 'user' : props.round))
const fontSize = computed(() => {
  const pixels = typeof props.size === 'number' ? props.size : Number.parseFloat(props.size)
  return Number.isFinite(pixels) ? `${Math.max(11, Math.round(pixels * 0.36))}px` : '11px'
})
const initials = computed(() => {
  const parts = props.name.trim().split(/\s+/).filter(Boolean)

  if (parts.length === 0) {
    return '?'
  }

  if (parts.length === 1) {
    return parts[0].slice(0, 2).toUpperCase()
  }

  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase()
})
const showImage = computed(() => Boolean(props.src) && !failed.value)

// Đường dẫn điều hướng của avatar: chuyển đến trang cộng đồng hoặc trang người dùng
const routeTarget = computed(() => {
  if (!props.clickable) return null
  if (props.to) return props.to
  if (props.type === 'community') {
    return props.name?.trim() ? `/community/${encodeURIComponent(props.name.trim())}` : null
  }
  if (props.type === 'user') {
    const userId = props.userId === null || props.userId === undefined ? '' : String(props.userId).trim()
    return userId ? `/user/${encodeURIComponent(userId)}` : null
  }
  return null
})

watch(
  () => props.src,
  () => {
    failed.value = false
  },
)
</script>

<template>
  <component
    :is="routeTarget ? 'RouterLink' : 'div'"
    :to="routeTarget || undefined"
    class="avatar"
    :class="{ 'is-clickable': Boolean(routeTarget) }"
    :title="routeTarget ? (type === 'community' ? `View community ${name}` : `View user ${name}`) : undefined"
  >
    <span class="avatar-media">
      <span
        class="avatar-box"
        :class="{ 'is-round': isRound }"
        :style="{ width: imageSize, height: imageSize, fontSize }"
        aria-hidden="true"
      >
        <img v-if="showImage" class="avatar-image" :src="src" :alt="alt" @error="failed = true" />
        <span v-else class="avatar-fallback">{{ initials }}</span>
      </span>
      <AdminBadge v-if="admin" class="avatar-admin-badge" :style="{ width: badgeSize, height: badgeSize }" />
    </span>
    <span v-if="showName && name" class="avatar-name">{{ name }}</span>
  </component>
</template>

<style scoped>
.avatar {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  max-width: 100%;
  text-decoration: none;
  color: inherit;
}

.avatar.is-clickable {
  cursor: pointer;
  transition: opacity 0.15s var(--ease);
}

.avatar.is-clickable:hover {
  opacity: 0.88;
}

.avatar.is-clickable:hover .avatar-name {
  color: var(--tx);
  text-decoration: underline;
  text-underline-offset: 2px;
}

.avatar.is-clickable:hover .avatar-box {
  border-color: var(--tx3);
}

.avatar-media {
  position: relative;
  display: inline-flex;
  flex: none;
}

.avatar-admin-badge {
  position: absolute;
  right: -3px;
  bottom: -3px;
  margin: 0;
}

.avatar-admin-badge :deep(svg) {
  width: 100%;
  height: 100%;
  min-width: 0;
  min-height: 0;
  /* Viền cùng màu nền để huy hiệu tách khỏi ảnh avatar. */
  filter: drop-shadow(0 0 1.5px var(--bg));
}

.avatar-box {
  display: inline-grid;
  flex: none;
  place-items: center;
  overflow: hidden;
  color: var(--tx2);
  background: var(--s2);
  border: 1px solid var(--line);
  border-radius: 2px;
  font-family: var(--f-head);
  font-weight: 500;
  line-height: 1;
  user-select: none;
  transition: border-color 0.15s var(--ease);
}

.avatar-box.is-round {
  border-radius: 50%;
}

.avatar-image {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-fallback {
  text-transform: uppercase;
}

.avatar-name {
  flex: 0 1 auto;
  min-width: 0;
  max-width: 100%;
  overflow: hidden;
  font: 500 12px var(--f-head);
  color: var(--tx2);
  text-overflow: ellipsis;
  white-space: nowrap;
  transition: color 0.15s var(--ease);
}
</style>
