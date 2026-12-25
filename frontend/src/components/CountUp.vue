<template><span class="count" :aria-label="label">{{ display }}</span></template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

const props = defineProps({ value: [Number, String], duration: { type: Number, default: 240 } })
const target = computed(() => props.value === null || props.value === '' ? NaN : Number(props.value))
const label = computed(() => Number.isFinite(target.value) ? String(target.value) : '—')
const display = ref('—')
let frame = null
let preference

function stop() {
  if (frame !== null) window.cancelAnimationFrame(frame)
  frame = null
}
function finish() {
  stop()
  display.value = label.value
}
function animate() {
  stop()
  const end = target.value
  const start = Number(display.value) || 0
  if (!Number.isFinite(end) || start === end || props.duration <= 0 || !preference || preference.matches ||
      typeof window.requestAnimationFrame !== 'function' || typeof window.cancelAnimationFrame !== 'function') {
    finish()
    return
  }
  const duration = Math.min(300, Math.max(100, props.duration))
  const precision = Number.isInteger(end) ? 0 : 1
  let started
  function tick(now) {
    started ??= now
    const t = Math.min((now - started) / duration, 1)
    if (t >= 1) { finish(); return }
    display.value = (start + (end - start) * (1 - (1 - t) ** 3)).toFixed(precision)
    frame = window.requestAnimationFrame(tick)
  }
  frame = window.requestAnimationFrame(tick)
}

onMounted(() => {
  if (typeof window !== 'undefined') {
    preference = window.matchMedia?.('(prefers-reduced-motion: reduce)')
    preference?.addEventListener?.('change', finish)
  }
  animate()
})
watch(target, animate)
onBeforeUnmount(() => {
  stop()
  preference?.removeEventListener?.('change', finish)
})
</script>

<style scoped>
.count { font-variant-numeric: tabular-nums; }
</style>
