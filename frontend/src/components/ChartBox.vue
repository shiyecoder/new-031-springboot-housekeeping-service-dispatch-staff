<template>
  <div ref="el" :style="{ height: height, width: '100%' }"></div>
</template>

<script setup>
import { onMounted, onUnmounted, ref, watch, nextTick } from 'vue'
import * as echarts from 'echarts'

/**
 * ECharts 容器：统一主题色、自动 resize、随 option 变化重绘。
 * 所有图表都走这个组件，避免每个页面各写一遍 init/dispose。
 */
const props = defineProps({
  option: { type: Object, required: true },
  height: { type: String, default: '180px' }
})

const el = ref(null)
let chart = null
let ro = null

const PALETTE = ['#0F7A6A', '#E08C3A', '#2E8B57', '#4A6E8A', '#8E6FA8', '#C97B5A', '#7A8C6B']

function render() {
  if (!el.value) return
  if (!chart) {
    chart = echarts.init(el.value, null, { renderer: 'canvas' })
  }
  const opt = {
    color: PALETTE,
    textStyle: { fontFamily: 'PingFang SC, Microsoft YaHei, sans-serif' },
    grid: { left: 8, right: 12, top: 28, bottom: 4, containLabel: true },
    tooltip: {
      backgroundColor: '#fff',
      borderColor: '#E6E1D7',
      textStyle: { color: '#23282B', fontSize: 12 },
      extraCssText: 'border-radius:12px;box-shadow:0 8px 24px rgba(58,38,48,.10);'
    },
    ...props.option
  }
  chart.setOption(opt, true)
}

onMounted(async () => {
  await nextTick()
  render()
  ro = new ResizeObserver(() => chart && chart.resize())
  ro.observe(el.value)
})

watch(() => props.option, () => render(), { deep: true })

onUnmounted(() => {
  if (ro) ro.disconnect()
  if (chart) chart.dispose()
  chart = null
})
</script>
