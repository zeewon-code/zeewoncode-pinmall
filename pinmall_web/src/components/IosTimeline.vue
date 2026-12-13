<script setup>
defineProps({
  items: { type: Array, default: () => [] }
})
</script>

<template>
  <div class="ios-timeline">
    <div
      v-for="(item, index) in items"
      :key="index"
      class="timeline-item"
      :class="{ latest: index === 0 }"
    >
      <span class="timeline-dot" />
      <div class="timeline-body">
        <span class="timeline-desc" :class="{ 'latest-step': index === 0 }">
          {{ item.title }}
        </span>
        <span class="timeline-time">{{ item.time }}</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ios-timeline {
  position: relative;
  padding-left: 18px;
}

.timeline-item {
  position: relative;
  display: flex;
  gap: var(--space-3);
  padding-bottom: var(--space-4);
}

.timeline-item:last-child {
  padding-bottom: 0;
}

.timeline-item::before {
  content: '';
  position: absolute;
  left: 4px;
  top: 12px;
  bottom: -4px;
  width: 1px;
  background: var(--color-separator);
}

.timeline-item:last-child::before {
  display: none;
}

.timeline-dot {
  position: absolute;
  left: 0;
  top: 5px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--color-label-tertiary);
}

.timeline-item.latest .timeline-dot {
  background: var(--color-brand);
  box-shadow: 0 0 0 4px var(--color-brand-tint);
}

.timeline-body {
  display: flex;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.timeline-desc {
  font-size: 14px;
  line-height: 1.5;
  color: var(--color-label-secondary);
}

.timeline-desc.latest-step {
  color: var(--color-label);
  font-weight: 600;
}

.timeline-time {
  font-size: 12px;
  color: var(--color-label-tertiary);
}
</style>
