<template>
  <button ref="button" class="tf-action" role="button" hover-class="none"
    :disabled="disabled" :aria-disabled="disabled" :tabindex="disabled ? -1 : 0">
    <slot />
  </button>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

const props = defineProps({ disabled: Boolean })
const button = ref(null)
// #ifdef H5
// uni-button has no native keyboard activation; UniApp's normalized currentTarget is not a DOM element.
function activate(event) {
  if (event.key !== 'Enter' && event.key !== ' ') return
  event.preventDefault()
  if (!props.disabled && !event.repeat) event.currentTarget.click()
}
onMounted(() => button.value.$el.addEventListener('keydown', activate))
onBeforeUnmount(() => button.value.$el.removeEventListener('keydown', activate))
// #endif
</script>
