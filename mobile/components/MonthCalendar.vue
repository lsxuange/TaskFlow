<template>
  <view class="month-calendar">
    <view class="calendar-grid weekdays"><text v-for="label in weekdays" :key="label">{{ label }}</text></view>
    <view class="calendar-grid">
      <template v-for="(date, index) in cells" :key="date || `blank-${index}`">
        <TfAction v-if="date" class="day-cell" :class="{ selected: date === selected, today: date === today }"
          :aria-pressed="date === selected" :aria-current="date === today ? 'date' : undefined"
          :aria-label="`${date}，已完成 ${counts[date]?.completed || 0} 项，共 ${counts[date]?.total || 0} 项`"
          @click="$emit('select', date)">
          <text class="day-number">{{ Number(date.slice(-2)) }}</text>
          <text class="day-count">{{ counts[date]?.total ? `${counts[date].completed}/${counts[date].total}` : '·' }}</text>
        </TfAction>
        <view v-else aria-hidden="true" />
      </template>
    </view>
    <text class="legend">日期下方：已完成 / 总任务</text>
  </view>
</template>
<script setup>
import { computed } from 'vue'
import { monthCells } from '../utils/schedule'
defineEmits(['select'])
const props = defineProps({ selected: { type: String, required: true }, today: String, counts: { type: Object, default: () => ({}) } })
const weekdays = ['一', '二', '三', '四', '五', '六', '日']
const cells = computed(() => monthCells(props.selected))
</script>
<style scoped>
.calendar-grid { display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 5px; }
.weekdays, .legend { font-size: 13px; color: var(--tf-muted); }
.weekdays { text-align: center; margin-bottom: 10px; }
.calendar-grid .day-cell { flex-direction: column; gap: 3px; min-width: 0; min-height: 62px; border: 1px solid transparent; border-radius: 12px; }
.day-number { font-size: 16px; font-weight: 550; }
.day-count { font-size: 12px; color: var(--tf-muted); font-variant-numeric: tabular-nums; overflow-wrap: anywhere; }
.day-cell.today { border-color: var(--tf-amber); }
.day-cell.selected { color: white; background: var(--tf-cobalt-deep); }
.day-cell.selected .day-count { color: inherit; }
.legend { display: block; text-align: right; margin-top: 15px; }
@media (hover: hover) and (pointer: fine) {
  .day-cell:not(.selected):hover { background: var(--tf-soft); }
}
@media (max-width: 767px) {
  .calendar-grid { gap: 2px; }
  .calendar-grid .day-cell { min-height: 48px; gap: 1px; border-radius: 8px; }
  .day-number { font-size: 14px; }
  .day-count { font-size: 11px; }
}
</style>
