<template>
  <div class="placeholder-page tf-page">
    <div class="placeholder-card tf-card">
      <div class="placeholder-icon">
        <TfIcon :type="icon" size="34" color="#4F7CFF" />
      </div>
      <span class="placeholder-title">{{ title }}</span>
      <span class="placeholder-desc">{{ description }}</span>
      <div class="placeholder-chip">批次 1 已完成认证骨架，该模块将在后续批次接入</div>
    </div>
  </div>
</template>

<script setup>
defineProps({
  icon: {
    type: String,
    default: 'compose'
  },
  title: {
    type: String,
    default: '功能建设中'
  },
  description: {
    type: String,
    default: '该页面已注册路由，业务功能将在后续批次实现。'
  }
})
</script>

<style scoped>
.placeholder-page {
  display: flex;
  align-items: flex-start;
  justify-content: center;
  padding: 3.75rem 1.25rem 2.5rem;
}

.placeholder-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding: 2.125rem 1.3125rem 1.75rem;
  text-align: center;
}

.placeholder-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 4.125rem;
  height: 4.125rem;
  background: linear-gradient(135deg, #eef3ff 0%, #e4edff 100%);
  border-radius: 1.25rem;
}

.placeholder-title {
  margin-top: 1rem;
  color: #1d2129;
  font-size: 1.125rem;
  font-weight: 700;
}

.placeholder-desc {
  margin-top: 0.5rem;
  color: #6b7890;
  font-size: 0.8125rem;
  line-height: 1.65;
}

.placeholder-chip {
  margin-top: 1.125rem;
  padding: 0.375rem 0.75rem;
  color: #6b7890;
  font-size: 0.6875rem;
  line-height: 1.5;
  background-color: #f5f7fb;
  border-radius: 31.2188rem;
}
</style>
