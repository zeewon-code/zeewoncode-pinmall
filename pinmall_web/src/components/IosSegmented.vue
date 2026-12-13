<script setup>
defineProps({
  modelValue: { default: null },
  options: { type: Array, required: true },
  ariaLabel: { type: String, default: '选项卡' }
})

const emit = defineEmits(['update:modelValue'])
</script>

<template>
  <div class="ios-segmented" role="tablist" :aria-label="ariaLabel">
    <button
      v-for="opt in options"
      :key="String(opt.value)"
      type="button"
      role="tab"
      class="ios-segment"
      :class="{ active: modelValue === opt.value }"
      :aria-selected="modelValue === opt.value"
      @click="emit('update:modelValue', opt.value)"
    >
      {{ opt.label }}
    </button>
  </div>
</template>

<style scoped>
.ios-segmented {
  display: inline-flex;
  max-width: 100%;
  gap: 3px;
  padding: 3px;
  border-radius: 10px;
  background: #e3e3e8;
  overflow-x: auto;
  scrollbar-width: none;
}

.ios-segmented::-webkit-scrollbar {
  display: none;
}

.ios-segment {
  height: 32px;
  padding: 0 14px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--color-label-secondary);
  font-family: inherit;
  font-size: 14px;
  white-space: nowrap;
  cursor: pointer;
  transition: background-color var(--motion-fast) var(--ease-out),
    color var(--motion-fast) var(--ease-out), box-shadow var(--motion-fast) var(--ease-out);
}

.ios-segment.active {
  background: var(--color-surface);
  color: var(--color-label);
  font-weight: 600;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.12);
}
</style>
