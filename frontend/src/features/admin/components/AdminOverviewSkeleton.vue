<template>
  <div class="overview-skeleton" role="status" aria-busy="true">
    <span class="sr-only">Loading platform overview</span>

    <div class="skeleton-content" aria-hidden="true">
      <div class="skeleton-kpis">
        <div v-for="index in 4" :key="index" class="skeleton-kpi">
          <span class="bone bone-short"></span>
          <span class="bone bone-value"></span>
          <span class="bone bone-spark"></span>
          <span class="bone bone-meta"></span>
        </div>
      </div>

      <div class="skeleton-hero">
        <div class="skeleton-hero-head">
          <span class="bone bone-short"></span>
          <span class="bone bone-big"></span>
          <span class="bone bone-meta"></span>
        </div>
        <span class="bone bone-chart"></span>
      </div>

      <div class="skeleton-donuts">
        <div v-for="index in 2" :key="index" class="skeleton-donut">
          <span class="bone bone-short"></span>
          <span class="bone bone-ring"></span>
          <span class="bone bone-legend"></span>
          <span class="bone bone-legend short"></span>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.overview-skeleton {
  display: grid;
  gap: var(--s-5);
}

.skeleton-content {
  display: grid;
  gap: var(--s-5);
}

.skeleton-kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--s-3);
}

.skeleton-kpi {
  display: grid;
  gap: var(--s-2);
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.bone {
  display: block;
  background: var(--s2);
  border-radius: 6px;
  animation: skeleton-pulse 1.2s ease-in-out infinite alternate;
}

.bone-short {
  width: 38%;
  height: 12px;
}

.bone-value {
  width: 46%;
  height: 26px;
}

.bone-spark {
  width: 100%;
  height: 30px;
  border-radius: var(--r-sm);
}

.bone-meta {
  width: 72%;
  height: 11px;
}

.skeleton-hero {
  display: grid;
  gap: var(--s-4);
  padding: var(--s-5);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.skeleton-hero-head {
  display: grid;
  gap: var(--s-2);
}

.bone-big {
  width: 180px;
  height: 34px;
}

.bone-chart {
  width: 100%;
  height: 280px;
  border-radius: var(--r-sm);
}

.skeleton-donuts {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--s-3);
}

.skeleton-donut {
  display: grid;
  justify-items: center;
  gap: var(--s-3);
  padding: var(--s-4);
  background: var(--s1);
  border: 1px solid var(--line);
  border-radius: var(--r);
}

.skeleton-donut .bone-short {
  justify-self: start;
  width: 30%;
}

.bone-ring {
  width: 120px;
  height: 120px;
  margin: var(--s-2) 0;
  border-radius: 50%;
}

.bone-legend {
  width: 78%;
  height: 12px;
}

.bone-legend.short {
  width: 54%;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  margin: -1px;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

@keyframes skeleton-pulse {
  from {
    opacity: 0.6;
  }

  to {
    opacity: 1;
  }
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

  .skeleton-hero {
    padding: var(--s-4);
  }

  .bone-chart {
    height: 220px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .bone {
    animation: none;
  }
}
</style>
