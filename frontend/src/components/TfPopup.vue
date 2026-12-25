<template>
  <ElDialog v-model="visible" :title="title" :show-close="false" append-to-body align-center destroy-on-close
    :class="center ? 'tf-popup tf-popup-center' : 'tf-popup tf-popup-bottom'"
    :transition="center ? 'dialog-fade' : 'sheet-slide'" :style="{ backgroundColor: background, borderRadius: radius }"
    :close-on-click-modal="dismissible" :close-on-press-escape="dismissible" @close="close">
    <slot />
  </ElDialog>
</template>
<script setup>
import { ref, onDeactivated } from 'vue'
import { ElDialog } from 'element-plus'

defineProps({
  title: { type: String, required: true }, center: Boolean,
  background: String, radius: String, dismissible: { type: Boolean, default: true }
})
const emit = defineEmits(['close'])
const visible = ref(false)
function open() { visible.value = true }
function close() {
  if (!visible.value) return
  visible.value = false
  emit('close')
}
onDeactivated(close)
defineExpose({ open, close })
</script>
