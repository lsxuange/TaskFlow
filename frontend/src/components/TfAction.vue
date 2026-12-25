<template>
  <button class="tf-action" type="button" :disabled="disabled" :aria-disabled="disabled">
    <slot />
  </button>
</template>
<script setup>
defineProps({ disabled: Boolean })
</script>
