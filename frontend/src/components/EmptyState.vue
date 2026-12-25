<template>
  <div class="empty-state tf-card" :role="error ? 'alert' : 'status'">
    <div class="icon" :class="{ error }"><TfIcon :type="error ? 'info' : 'list'" size="26" color="currentColor" /></div>
    <span class="empty-title">{{ title }}</span>
    <span v-if="description" class="empty-description">{{ description }}</span>
    <TfAction v-if="action" class="empty-action" @click="$emit('action')">{{ action }}</TfAction>
  </div>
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
