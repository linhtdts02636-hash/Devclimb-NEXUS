<script setup>
defineProps({
  eyebrow: { type: String, default: 'Platform admin' },
  title: { type: String, required: true },
  description: { type: String, default: '' },
})
</script>

<template>
  <header class="admin-page-head">
    <div>
      <p class="admin-eyebrow">{{ eyebrow }}</p>
      <h1>{{ title }}</h1>
      <p v-if="description" class="admin-lede">{{ description }}</p>
    </div>
    <slot name="aside" />
  </header>
</template>
