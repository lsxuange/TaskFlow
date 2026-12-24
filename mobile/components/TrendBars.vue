<template>
  <view class="trend" :class="{ dense: items.length > 8 }">
    <view class="trend-tools">
      <view v-if="current && !table" class="readout" role="tooltip">
        <text class="amount">{{ current.count }} {{ unit }}</text> {{ current.period }}
      </view>
      <text v-else class="caption">{{ caption }}</text>
      <TfAction class="tf-link" :aria-label="`${title}：${table ? '查看图表' : '查看表格'}`" @click="table = !table">
        {{ table ? '图表' : '表格' }}
      </TfAction>
    </view>
    <scroll-view v-if="table" scroll-y class="trend-table" role="table" :aria-label="title">
      <view class="data-row" role="row"><text role="columnheader">日期</text><text role="columnheader">{{ title }}（{{ unit }}）</text></view>
      <view v-for="item in items" :key="item.period" class="data-row" role="row">
        <text role="cell">{{ item.period }}</text><text role="cell">{{ item.count }}</text>
      </view>
    </scroll-view>
    <scroll-view v-else scroll-x class="trend-scroll" :aria-label="title" @mouseleave="highlight = null">
      <view class="trend-bars">
        <TfAction v-for="(item, index) in items" :key="item.period" class="trend-column"
          :class="{ highlighted: current === item }" :aria-label="`${item.period}，${title} ${item.count} ${unit}`"
          @mouseenter="highlight = index" @focus="highlight = index" @click="highlight = index"
          @blur="highlight = null" @keydown.esc="highlight = null">
          <view class="bar-track" aria-hidden="true">
            <text v-if="item.count && index === peak" class="peak">{{ item.count }}</text>
            <view class="bar" :style="{ height: `${max ? item.count / max * 100 : 0}%` }" />
          </view>
          <text class="tick" aria-hidden="true">{{ items.length <= 8 || index % 5 === 0 || index === items.length - 1 ? item.label : '' }}</text>
        </TfAction>
      </view>
    </scroll-view>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
const props = defineProps({
  items: { type: Array, default: () => [] },
  title: { type: String, required: true },
  caption: String,
  unit: String
})
const highlight = ref(null), table = ref(false)
const max = computed(() => Math.max(0, ...props.items.map(item => item.count)))
const peak = computed(() => props.items.findIndex(item => item.count === max.value))
const current = computed(() => props.items[highlight.value])
</script>

<style scoped>
.trend { font-variant-numeric: tabular-nums; }
.trend-tools, .data-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.trend-tools { min-height: 40px; font-size: 13px; color: var(--tf-muted); }
.trend-tools .tf-link { color: var(--chart-link); }
.readout .amount { color: var(--tf-ink); font-size: 15px; font-weight: 700; margin-right: 8px; }
.trend-scroll, .trend-table { width: 100%; height: 190px; }
.trend-table { font-size: 14px; }
.data-row { padding: 8px 4px; border-bottom: 1px solid var(--tf-line); }
.data-row:first-child { font-weight: 600; }
.trend-bars { display: flex; padding: 4px 0; }
.trend-bars .trend-column { flex: 1 0 40px; min-width: 0; flex-direction: column; padding: 24px 0 2px; gap: 8px; outline-offset: -2px; }
.bar-track { position: relative; width: 100%; height: 116px; display: flex; align-items: flex-end; justify-content: center; border-bottom: 1px solid var(--tf-line); }
.bar { width: 42%; max-width: 24px; border-radius: 4px 4px 0 0; background: var(--chart-mark); transform-origin: bottom; }
.peak { position: absolute; bottom: 100%; color: var(--tf-ink); font-size: 12px; font-weight: 650; }
.tick { font-size: 12px; color: var(--tf-muted); line-height: 18px; min-height: 18px; white-space: nowrap; }
.trend-column.highlighted { background: var(--tf-soft); }
.highlighted .bar { opacity: .8; }
.dense .trend-column { flex-basis: 30px; }
.dense .trend-column:first-child, .dense .trend-column:last-child { flex-basis: 40px; }
@media (prefers-reduced-motion: no-preference) {
  .bar { animation: bar-enter 200ms var(--tf-ease); transition: opacity 120ms ease; }
}
@keyframes bar-enter { from { opacity: .3; transform: scaleY(.6); } to { opacity: 1; transform: scaleY(1); } }
@media (forced-colors: active), print {
  .bar { background: repeating-linear-gradient(45deg, CanvasText 0 2px, Canvas 2px 4px); forced-color-adjust: none; }
}
</style>
