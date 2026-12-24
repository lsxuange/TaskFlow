<template>
  <view class="placeholder-page tf-page">
    <view class="placeholder-card tf-card">
      <view class="placeholder-icon">
        <uni-icons :type="icon" size="34" color="#4F7CFF" />
      </view>
      <text class="placeholder-title">{{ title }}</text>
      <text class="placeholder-desc">{{ description }}</text>
      <view class="placeholder-chip">批次 1 已完成认证骨架，该模块将在后续批次接入</view>
    </view>
  </view>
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
  padding: 120rpx 40rpx 80rpx;
}

.placeholder-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  padding: 68rpx 42rpx 56rpx;
  text-align: center;
}

.placeholder-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 132rpx;
  height: 132rpx;
  background: linear-gradient(135deg, #eef3ff 0%, #e4edff 100%);
  border-radius: 40rpx;
}

.placeholder-title {
  margin-top: 32rpx;
  color: #1d2129;
  font-size: 36rpx;
  font-weight: 700;
}

.placeholder-desc {
  margin-top: 16rpx;
  color: #6b7890;
  font-size: 26rpx;
  line-height: 1.65;
}

.placeholder-chip {
  margin-top: 36rpx;
  padding: 12rpx 24rpx;
  color: #6b7890;
  font-size: 22rpx;
  line-height: 1.5;
  background-color: #f5f7fb;
  border-radius: 999rpx;
}
</style>
