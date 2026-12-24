<template>
  <view class="auth-page">
    <view class="brand"><view class="tf-brand-mark" aria-hidden="true" />TaskFlow</view>
    <view class="auth-inner">
      <view class="brand-copy">
        <view class="slogan">把计划落到<text class="highlight">今天</text>。</view>
        <text class="brand-slogan">安排任务，查看日程，留一点时间复盘。</text>
        <image class="desk" src="/static/desk.svg" mode="aspectFit" aria-hidden="true" />
      </view>
      <view class="auth-card">
        <view class="tf-segments" role="group" aria-label="账号操作">
          <TfAction :class="{ 'is-active': mode === 'login' }" :aria-pressed="mode === 'login'" :disabled="submitting" @click="switchMode('login')">登录</TfAction>
          <TfAction :class="{ 'is-active': mode === 'register' }" :aria-pressed="mode === 'register'" :disabled="submitting" @click="switchMode('register')">注册</TfAction>
        </view>
        <view class="form-heading">
          <text class="tf-title">{{ mode === 'login' ? '欢迎回来' : '创建账号' }}</text>
          <text class="tf-caption">{{ mode === 'login' ? '登录 TaskFlow，继续今天的计划。' : '填写账号和密码，昵称可以稍后补充。' }}</text>
        </view>
        <view :key="mode">
          <view class="field-group">
            <text class="field-label">账号</text>
            <view class="field-box" :class="{ 'is-focused': focusedField === 'username', 'is-error': !!errors.username }">
              <uni-icons type="person" size="19" color="#526e85" />
              <input v-model="form.username" class="field-input" type="text" maxlength="20" aria-label="账号"
                placeholder="4~20 位字母、数字或下划线" placeholder-class="field-placeholder" confirm-type="next"
                :disabled="submitting" @focus="focusedField = 'username'" @blur="focusedField = ''" @input="clearError('username')" />
            </view>
            <text v-if="errors.username" class="field-error" role="alert">{{ errors.username }}</text>
          </view>
          <view v-if="mode === 'register'" class="field-group">
            <text class="field-label">昵称 <text class="field-optional">选填</text></text>
            <view class="field-box" :class="{ 'is-focused': focusedField === 'nickname', 'is-error': !!errors.nickname }">
              <uni-icons type="compose" size="19" color="#526e85" />
              <input v-model="form.nickname" class="field-input" type="text" maxlength="50" aria-label="昵称"
                placeholder="给自己起个昵称" placeholder-class="field-placeholder" confirm-type="next"
                :disabled="submitting" @focus="focusedField = 'nickname'" @blur="focusedField = ''" @input="clearError('nickname')" />
            </view>
            <text v-if="errors.nickname" class="field-error" role="alert">{{ errors.nickname }}</text>
          </view>
          <view class="field-group">
            <text class="field-label">密码</text>
            <view class="field-box" :class="{ 'is-focused': focusedField === 'password', 'is-error': !!errors.password }">
              <uni-icons type="locked" size="19" color="#526e85" />
              <input v-model="form.password" class="field-input" type="text" :password="!showPassword" maxlength="20" aria-label="密码"
                placeholder="请输入 6~20 位密码" placeholder-class="field-placeholder" :confirm-type="mode === 'login' ? 'done' : 'next'"
                :disabled="submitting" @focus="focusedField = 'password'" @blur="focusedField = ''" @input="clearError('password')"
                @confirm="mode === 'login' && handleSubmit()" />
              <TfAction class="field-action" :aria-label="showPassword ? '隐藏密码' : '显示密码'" @click="showPassword = !showPassword">
                <uni-icons :type="showPassword ? 'eye' : 'eye-slash'" size="20" color="#526e85" />
              </TfAction>
            </view>
            <text v-if="errors.password" class="field-error" role="alert">{{ errors.password }}</text>
          </view>
          <view v-if="mode === 'register'" class="field-group">
            <text class="field-label">确认密码</text>
            <view class="field-box" :class="{ 'is-focused': focusedField === 'confirmPassword', 'is-error': !!errors.confirmPassword }">
              <uni-icons type="locked" size="19" color="#526e85" />
              <input v-model="form.confirmPassword" class="field-input" type="text" :password="!showConfirmPassword" maxlength="20" aria-label="确认密码"
                placeholder="请再次输入密码" placeholder-class="field-placeholder" confirm-type="done" :disabled="submitting"
                @focus="focusedField = 'confirmPassword'" @blur="focusedField = ''" @input="clearError('confirmPassword')" @confirm="handleSubmit" />
              <TfAction class="field-action" :aria-label="showConfirmPassword ? '隐藏确认密码' : '显示确认密码'" @click="showConfirmPassword = !showConfirmPassword">
                <uni-icons :type="showConfirmPassword ? 'eye' : 'eye-slash'" size="20" color="#526e85" />
              </TfAction>
            </view>
            <text v-if="errors.confirmPassword" class="field-error" role="alert">{{ errors.confirmPassword }}</text>
          </view>
          <MagneticButton class="submit-btn" :loading="submitting" @click="handleSubmit">
            {{ mode === 'login' ? (submitting ? '登录中…' : '登录') : (submitting ? '注册中…' : '注册') }}
          </MagneticButton>
          <view class="switch-hint">
            <text>{{ mode === 'login' ? '还没有账号？' : '已有账号？' }}</text>
            <TfAction class="tf-link" :disabled="submitting" @click="switchMode(mode === 'login' ? 'register' : 'login')">
              {{ mode === 'login' ? '立即注册' : '返回登录' }}
            </TfAction>
          </view>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { login, register } from '../../api/auth'
import { useUserStore } from '../../store/user'
import MagneticButton from '../../components/MagneticButton.vue'

const USERNAME_PATTERN = /^[A-Za-z0-9_]{4,20}$/
const userStore = useUserStore()
const mode = ref('login')
const submitting = ref(false)
const focusedField = ref('')
const showPassword = ref(false)
const showConfirmPassword = ref(false)
const form = reactive({ username: '', nickname: '', password: '', confirmPassword: '' })
const errors = reactive({ username: '', nickname: '', password: '', confirmPassword: '' })

function clearError(field) { errors[field] = '' }
function clearErrors() { Object.keys(errors).forEach(clearError) }
function switchMode(nextMode) {
  if (submitting.value || mode.value === nextMode) return
  mode.value = nextMode
  clearErrors()
  form.password = ''
  form.confirmPassword = ''
  showPassword.value = false
  showConfirmPassword.value = false
}

function validate() {
  clearErrors()
  if (!form.username) errors.username = '请输入账号'
  else if (!USERNAME_PATTERN.test(form.username)) errors.username = '账号需为 4~20 位字母、数字或下划线'
  if (!form.password) errors.password = '请输入密码'
  else if (form.password.length < 6 || form.password.length > 20 || !form.password.trim()) {
    errors.password = '密码需为 6~20 位，且不能全为空格'
  }
  if (mode.value === 'register') {
    if (form.nickname && form.nickname.length > 50) errors.nickname = '昵称不能超过 50 个字符'
    if (!form.confirmPassword) errors.confirmPassword = '请再次输入密码'
    else if (form.confirmPassword !== form.password) errors.confirmPassword = '两次输入的密码不一致'
  }
  return !Object.values(errors).some(Boolean)
}

async function handleSubmit() {
  if (submitting.value || !validate()) return
  submitting.value = true
  try {
    if (mode.value === 'login') {
      const data = await login({ username: form.username, password: form.password })
      userStore.setLogin(data.token, data.user)
      uni.showToast({ title: '登录成功', icon: 'success', duration: 1500 })
      uni.reLaunch({ url: '/pages/workbench/index' })
      return
    }
    const payload = { username: form.username, password: form.password }
    if (form.nickname.trim()) payload.nickname = form.nickname.trim()
    await register(payload)
    mode.value = 'login'
    clearErrors()
    form.nickname = ''
    form.password = ''
    form.confirmPassword = ''
    showPassword.value = false
    showConfirmPassword.value = false
    uni.showToast({ title: '注册成功，请登录', icon: 'success', duration: 1800 })
  } catch {
    // 请求层已展示错误；保留输入，便于重试。
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  padding: calc(28px + var(--status-bar-height, 0px)) clamp(28px, 6vw, 100px) 32px;
  background: linear-gradient(140deg, transparent 26%, rgba(255,255,255,.55) 46%, transparent 55%),
    radial-gradient(ellipse at 95% 100%, #c9e2f6, transparent 48%),
    linear-gradient(125deg, #c9e2f6, #f1faff 72%);
}
.brand { display: flex; align-items: center; gap: 10px; width: 100%; max-width: 1280px; margin: 0 auto; font-size: 22px; letter-spacing: -.7px; font-weight: 800; color: #083b67; }
.auth-inner { flex: 1; display: grid; align-items: center; grid-template-columns: minmax(0, 1fr) minmax(340px, 420px); gap: 6%; width: 100%; max-width: 1080px; margin: auto; padding: 36px 0 54px; }
.brand-copy { min-width: 0; text-align: center; }
.slogan { font-size: clamp(28px, 3.8vw, 54px); font-weight: 800; letter-spacing: -.045em; line-height: 1.4; color: #073d6a; }
.highlight { position: relative; isolation: isolate; }
.highlight::before { content: ''; position: absolute; z-index: -1; height: .55em; border-radius: 4px; transform: rotate(-3deg); background: linear-gradient(100deg, #ffca5d, var(--tf-amber)); left: -.04em; right: -.05em; bottom: .06em; }
.brand-slogan { display: block; margin-top: 12px; color: #3e6382; font-size: clamp(14px, 1.3vw, 17px); }
.desk { display: block; width: 98%; max-width: 530px; height: clamp(210px, 26vw, 340px); margin: 18px auto 0; pointer-events: none; }
.auth-card { min-width: 0; border: 1px solid #fff; background: rgba(255,255,255,.94); padding: clamp(24px, 2.7vw, 40px); border-radius: 26px; box-shadow: 0 24px 70px rgba(16,75,126,.11), 0 3px 10px rgba(16,75,126,.04); }
.auth-card .tf-segments { display: flex; background: var(--tf-soft); }
.auth-card .tf-segments .tf-action { font-size: 14px; padding: 9px; }
.form-heading { margin: 26px 0 22px; }
.field-group { margin-bottom: 18px; }
.field-optional { margin-left: 6px; color: var(--tf-muted); font-weight: 400; font-size: 12px; }
.auth-card .submit-btn { width: 100%; margin-top: 8px; }
.auth-card .submit-btn :deep(.magnet-face) { min-height: 48px; font-size: 16px; }
.switch-hint { display: flex; justify-content: center; align-items: center; gap: 4px; margin-top: 12px; font-size: 13px; color: var(--tf-muted); }
@media (max-width: 960px) { .auth-inner { gap: 24px; } .auth-page { padding-inline: 26px; } }
@media (max-width: 767px) {
  .auth-page { padding: calc(22px + var(--status-bar-height, 0px)) 18px 28px; }
  .auth-inner { display: block; margin: auto; max-width: 440px; padding: 32px 0 0; }
  .brand { max-width: 440px; font-size: 20px; }
  .brand-copy { margin: 0 0 24px; text-align: left; }
  .brand-slogan { margin-top: 6px; font-size: 14px; }
  .desk { display: none; }
  .auth-card { width: 100%; padding: 22px 20px 18px; border-radius: 20px; }
  .auth-card .tf-segments, .auth-card .field-box, .auth-card .submit-btn { width: 100%; }
  .auth-card .field-box { min-width: 0; }
  .auth-card .field-input { min-width: 0; }
  .auth-card .submit-btn { margin-right: 0; margin-left: 0; }
  .form-heading { margin: 20px 0 18px; }
}
@media (max-width: 767px) and (max-height: 710px) {
  .brand-copy { display: none; }
  .auth-inner { padding-top: 20px; }
}
</style>
