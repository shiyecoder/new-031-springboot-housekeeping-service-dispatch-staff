<template>
  <div class="stat">
    <div class="ic" :class="tone">
      <el-icon><component :is="icon" /></el-icon>
    </div>
    <div>
      <div class="v num">
        {{ value }}<small v-if="unit">{{ unit }}</small>
      </div>
      <div class="k">{{ label }}</div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  icon: { type: String, default: 'DataLine' },
  tone: { type: String, default: '' },
  value: { type: [String, Number], default: 0 },
  unit: { type: String, default: '' },
  label: { type: String, default: '' }
})
</script>
