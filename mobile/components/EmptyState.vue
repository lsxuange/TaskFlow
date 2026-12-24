<template>
  <view class="empty-state tf-card" :role="error ? 'alert' : 'status'">
    <view class="icon" :class="{ error }"><uni-icons :type="error ? 'info' : 'list'" size="26" color="currentColor" /></view>
    <text class="empty-title">{{ title }}</text>
    <text v-if="description" class="empty-description">{{ description }}</text>
    <TfAction v-if="action" class="empty-action" @click="$emit('action')">{{ action }}</TfAction>
  </view>
</template>
<script setup>
defineProps({ title: String, description: String, action: String, error: Boolean })
defineEmits(['action'])
</script>
<style scoped>
.empty-state { padding: 36px 18px; text-align: center; overflow-wrap: anywhere; }
.icon { display: grid; place-items: center; width: 52px; height: 52px; border-radius: 18px; margin: auto; color: var(--tf-cobalt-deep); background: var(--tf-soft); }
.icon.error { background: var(--tf-warm); color: var(--tf-warning); }
.empty-title { display: block; margin-top: 14px; font-size: 16px; font-weight: 650; }
.empty-description { display: block; margin: 8px 0 0; color: var(--tf-muted); font-size: 14px; }
.empty-state .empty-action { margin-top: 16px; padding: 10px 18px; background: var(--tf-soft); color: var(--tf-cobalt-deep); font-size: 14px; font-weight: 600; }
.empty-state .empty-action:hover { background: var(--tf-mist-blue); }
</style>
