<template>
  <span class="tag" :class="[meta.cls, { plain }]">{{ meta.text }}</span>
</template>

<script setup>
import { computed } from 'vue'

/**
 * 状态标签：传 map（如 ORDER_STATUS）与 value，自动取文案与配色。
 * 找不到时回退成中性灰，不抛错。
 */
const props = defineProps({
  value: { type: [Number, String], default: null },
  map: { type: Object, required: true },
  plain: { type: Boolean, default: false }
})

const meta = computed(() => props.map[props.value] || { text: '—', cls: '' })
</script>
