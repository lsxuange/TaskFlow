<template>
  <div class="metric tf-card" :class="[metric.tone, { wide: metric.wide }]">
    <div class="metric-head">
      <span class="metric-label">{{ metric.label }}</span>
      <span class="metric-icon"><TfIcon :type="metric.icon" size="20" :color="metric.color" /></span>
    </div>
    <span class="metric-value"><CountUp :value="value" /></span>
    <span class="metric-desc">{{ metric.desc }}</span>
  </div>
</template>
<script setup>
import CountUp from './CountUp.vue'

defineProps({
  metric: { type: Object, required: true },
  value: { type: [Number, String], default: null }
})
</script>
<style scoped>
.metric { padding: 16px 18px 18px; min-width: 0; }
.metric.wide { grid-column: 1 / -1; }
.metric-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.metric-label { min-width: 0; color: #51697f; font-size: 13px; font-weight: 600; }
.metric-icon { flex: none; display: grid; place-items: center; width: 38px; height: 38px; border-radius: 11px; background: #eaf5ff; }
.green .metric-icon { background: #e8f8f0; }
.red .metric-icon { background: #fff1f0; }
.amber .metric-icon { background: #fff4e2; }
.metric-value { display: block; margin-top: 10px; color: #102a43; font-size: 30px; font-weight: 750; line-height: 1.2; letter-spacing: -.02em; overflow-wrap: anywhere; font-variant-numeric: tabular-nums; }
.metric-desc { display: block; margin-top: 6px; color: #7b91a6; font-size: 12px; line-height: 1.45; }
@media (min-width: 768px) {
  .metric.wide { grid-column: auto; }
  .metric { padding: 18px 20px 20px; }
  .metric-value { font-size: 32px; }
}
</style>
