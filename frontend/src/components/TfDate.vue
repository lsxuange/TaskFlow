<template>
  <div v-if="$slots.default" class="date-trigger">
    <ElPopover ref="popover" trigger="click" placement="bottom" :disabled="disabled" :width="'auto'"
      :persistent="false" popper-class="tf-calendar" :show-arrow="false">
      <template #reference><slot /></template>
      <ElDatePickerPanel :model-value="modelValue" value-format="YYYY-MM-DD" :disabled-date="disabledDate"
        :border="false" @update:model-value="select" />
    </ElPopover>
  </div>
  <div v-else class="date-field">
    <ElDatePicker :model-value="modelValue" type="date" value-format="YYYY-MM-DD" placeholder="选择日期"
      :aria-label="label" class="tf-date" popper-class="tf-calendar" :clearable="false" :editable="false"
      :disabled="disabled" :disabled-date="disabledDate" @update:model-value="select" />
    <TfAction v-if="clearable && modelValue" class="clear-date" :aria-label="`清除${label}`" :disabled="disabled" @click="select('')">
      <TfIcon type="clear" size="19" color="currentColor" />
    </TfAction>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import { ElDatePicker, ElDatePickerPanel, ElPopover } from 'element-plus'

const props = defineProps({
  modelValue: String, disabled: Boolean, label: String, clearable: Boolean,
  start: { type: String, default: '1000-01-01' }, end: { type: String, default: '9999-12-31' }
})
const emit = defineEmits(['update:modelValue'])
const popover = ref(null)
function select(value) {
  emit('update:modelValue', value || '')
  popover.value?.hide()
}
function disabledDate(date) {
  const key = [date.getFullYear(), date.getMonth() + 1, date.getDate()].map(n => String(n).padStart(2, '0')).join('-')
  return date.getFullYear() < 1000 || date.getFullYear() > 9999 || key < props.start || key > props.end
}
</script>
