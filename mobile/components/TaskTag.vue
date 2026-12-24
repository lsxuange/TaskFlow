<template>
  <TfAction v-if="clickable" class="task-tag" :class="value" :aria-label="`更改优先级，当前${label}`" @click.stop="$emit('click')">
    {{ label }}<uni-icons type="arrow-down" color="currentColor" size="11" />
  </TfAction>
  <text v-else class="task-tag" :class="value" @click.stop>{{ label }}</text>
</template>
<script setup>
import { computed } from 'vue'
import { statusLabel, priorityLabel } from '../utils/task'
const props = defineProps({ value: String, type: { type: String, default: 'status' }, clickable: Boolean })
defineEmits(['click'])
const label = computed(() => props.type === 'priority' ? `${priorityLabel(props.value)}优先级` : statusLabel(props.value))
</script>
<style scoped>
.task-tag, .tf-action.task-tag { display: inline-flex; align-items: center; gap: 5px; padding: 5px 9px; font-size: 12px; font-weight: 550; border-radius: 8px; line-height: 1.45; white-space: nowrap; }
.task-tag.TODO, .task-tag.LOW { background: #edf2f6; color: #4b6175; }
.task-tag.IN_PROGRESS, .task-tag.MEDIUM { background: var(--tf-soft); color: #0062a4; }
.task-tag.HIGH { background: var(--tf-warm); color: var(--tf-warning); }
.task-tag.DONE { background: #e6f6ee; color: #146745; }
.task-tag.URGENT { background: #fff0f0; color: #b62d3a; }
.task-tag.tf-action:hover { box-shadow: inset 0 0 0 1px currentColor; }
</style>
