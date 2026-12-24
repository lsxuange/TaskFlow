<template>
  <TfAction ref="target" class="magnet" :disabled="disabled || loading" :aria-busy="loading">
    <view class="magnet-face tf-btn tf-btn-primary"><slot /></view>
  </TfAction>
</template>

<script setup>
import { usePointerMotion } from '../utils/motion'

const props = defineProps({ disabled: Boolean, loading: Boolean })
const offset = value => `${Math.max(-4, Math.min(4, value * .1))}px`
const target = usePointerMotion((style, x, y, rect) => {
  if (props.disabled || props.loading) return
  style.setProperty('--tf-x', offset(x - rect.width / 2))
  style.setProperty('--tf-y', offset(y - rect.height / 2))
})
</script>

<style scoped>
.magnet-face { width: 100%; gap: 6px; pointer-events: none; }
@media (hover: hover) and (pointer: fine) and (prefers-reduced-motion: no-preference) {
  .magnet-face { transition: transform var(--tf-motion-fast) var(--tf-ease); }
  .magnet:hover:not([disabled]) .magnet-face { transform: translate3d(var(--tf-x, 0), var(--tf-y, 0), 0); }
  .magnet:active:not([disabled]) .magnet-face { transform: scale(.98); }
}
</style>
