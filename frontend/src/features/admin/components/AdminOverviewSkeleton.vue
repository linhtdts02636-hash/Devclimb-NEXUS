<script setup>
import SkeletonCard from '../../../components/common/SkeletonCard.vue'
</script>

<template>
  <div class="overview-skeleton">
    <div class="skeleton-kpis">
      <SkeletonCard v-for="index in 4" :key="index" height="132px" :label="index === 1 ? 'Loading platform overview' : ''" />
    </div>

    <SkeletonCard height="360px" />

    <div class="skeleton-donuts">
      <SkeletonCard v-for="index in 2" :key="index" height="240px" />
    </div>
  </div>
</template>

<style scoped>
.overview-skeleton {
  display: grid;
  gap: var(--s-5);
}

.skeleton-kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--s-3);
}

.skeleton-donuts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--s-3);
}

@media (max-width: 980px) {
  .skeleton-kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .skeleton-kpis,
  .skeleton-donuts {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
