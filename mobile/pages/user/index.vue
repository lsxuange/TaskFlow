<template>
  <AppHeader />
  <view class="profile-page tf-page">
    <view class="hero-card">
      <view class="hero-circle circle-one"></view>
      <view class="hero-circle circle-two"></view>
      <view class="hero-content">
        <view class="hero-main">
          <view class="avatar-ring">
            <image class="avatar-image" :src="avatarUrl" mode="aspectFill" />
          </view>
          <view class="hero-copy">
            <view class="name-line">
              <text class="nickname">{{ displayNickname }}</text>
              <text class="role-chip">{{ roleLabel }}</text>
            </view>
            <text class="account-name">@{{ user?.username || '--' }}</text>
            <view class="status-line">
              <view
                class="status-dot"
                :class="{ 'is-disabled': user && user.status !== 1 }"
              ></view>
              <text>账号状态 · {{ statusLabel }}</text>
            </view>
          </view>
        </view>

        <view class="hero-footer">
          <view class="meta-block">
            <text class="meta-label">注册时间</text>
            <text class="meta-value">{{ joinDate }}</text>
          </view>
          <TfAction class="refresh-btn" :disabled="loading" @click="loadProfile">
            <uni-icons type="refreshempty" size="16" color="#FFFFFF" />
            <text>{{ loading ? '加载中' : '刷新资料' }}</text>
          </TfAction>
        </view>
      </view>
    </view>

    <view v-if="!user && !loading" class="empty-card tf-card" @click="loadProfile">
      <uni-icons type="info" size="22" color="#86909C" />
      <text>资料加载失败，点击重试</text>
    </view>

    <view class="section-block">
      <text class="section-title">快捷入口</text>
      <view class="menu-card tf-card">
        <TfAction class="menu-row" @click="profileEditor.open()">
          <view class="menu-icon icon-blue"><uni-icons type="person" size="20" color="#038DEC" /></view>
          <view class="menu-copy"><text class="menu-title">修改昵称</text><text class="menu-desc">设置你的个人昵称</text></view>
          <uni-icons type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction class="menu-row" @click="categoryManager.open()">
          <view class="menu-icon icon-blue"><uni-icons type="list" size="20" color="#038DEC" /></view>
          <view class="menu-copy"><text class="menu-title">分类管理</text><text class="menu-desc">维护任务分类、颜色与排序</text></view>
          <uni-icons type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction class="menu-row" @click="goStatistics">
          <view class="menu-icon icon-blue"><uni-icons type="bars" size="20" color="#038DEC" /></view>
          <view class="menu-copy"><text class="menu-title">数据统计</text><text class="menu-desc">查看完成率、趋势与复盘概览</text></view>
          <uni-icons type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction v-if="userStore.isAdmin" class="menu-row" @click="goAdminUsers">
          <view class="menu-icon icon-amber"><uni-icons type="staff" size="20" color="#995900" /></view>
          <view class="menu-copy"><text class="menu-title">用户管理</text><text class="menu-desc">查询用户资料与管理账号状态</text></view>
          <uni-icons type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction v-if="userStore.isAdmin" class="menu-row" @click="goAdminStatistics">
          <view class="menu-icon icon-amber"><uni-icons type="bars" size="20" color="#995900" /></view>
          <view class="menu-copy"><text class="menu-title">平台统计</text><text class="menu-desc">查看全平台用户、任务与复盘概览</text></view>
          <uni-icons type="right" size="16" color="#526e85" />
        </TfAction>
      </view>
    </view>

    <view class="section-block">
      <text class="section-title">账号与安全</text>
      <view class="menu-card tf-card">
        <TfAction class="menu-row" @click="openPasswordPopup">
          <view class="menu-icon icon-blue"><uni-icons type="locked" size="20" color="#038DEC" /></view>
          <view class="menu-copy">
            <text class="menu-title">修改密码</text>
            <text class="menu-desc">定期更换密码，保护账号安全</text>
          </view>
          <uni-icons type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction class="menu-row" :disabled="loggingOut" @click="handleLogout">
          <view class="menu-icon icon-red"><view class="power-icon" /></view>
          <view class="menu-copy">
            <text class="menu-title is-danger">{{ loggingOut ? '退出中…' : '退出登录' }}</text>
            <text class="menu-desc">退出后需要重新登录才能继续使用</text>
          </view>
          <uni-icons type="right" size="16" color="#526e85" />
        </TfAction>
      </view>
    </view>

    <view class="section-block preferences">
      <text class="section-title">提醒与偏好</text>
      <view class="menu-card tf-card">
        <text v-if="settings.loading" class="settings-hint">正在加载设置…</text>
        <view v-for="item in reminderOptions" :key="item.key" class="menu-row settings-row" :class="{ 'settings-disabled': !settings.loaded || settings.loading || (item.key !== 'reminderEnabled' && !settings.value.reminderEnabled) }">
          <text>{{ item.label }}</text>
          <switch :checked="settings.value[item.key]" color="#038DEC" :aria-label="item.label" role="switch" :aria-checked="settings.value[item.key]" :disabled="!settings.loaded || settings.loading || (item.key !== 'reminderEnabled' && !settings.value.reminderEnabled)" @change="settings.change(item.key, $event.detail.value)" />
        </view>
        <view class="settings-view">
          <text>默认任务视图</text>
          <view class="tf-segments" role="group" aria-label="默认任务视图">
            <TfAction v-for="item in taskViews" :key="item.value" :class="{ 'is-active': settings.value.defaultTaskView === item.value }"
              :aria-pressed="settings.value.defaultTaskView === item.value" :disabled="!settings.loaded || settings.loading"
              @click="settings.change('defaultTaskView', item.value)">{{ item.label }}</TfAction>
          </view>
        </view>
        <text v-if="settings.saving" class="settings-hint">正在保存…</text>
        <text v-if="settings.error" class="settings-retry" @click="settings.load(true)">{{ settings.error }} · 点击重新加载</text>
        <text class="settings-hint">关闭日期提醒不会影响任务完成通知；重新开启不会立即补发。</text>
      </view>
    </view>
    <text class="version-text">TaskFlow v1.0.0 · 把计划落到今天</text>
    <CategoryManager ref="categoryManager" />
    <ProfileEditor ref="profileEditor" />

    <uni-popup
      ref="passwordPopup"
      type="bottom"
      background-color="#FFFFFF"
      border-radius="20px 20px 0 0"
      :safe-area="true"
      :is-mask-click="!changingPassword"
    >
      <view class="sheet">
        <view class="sheet-header">
          <view>
            <text class="sheet-title">修改密码</text>
            <text class="sheet-subtitle">修改成功后将清除登录状态，请使用新密码重新登录</text>
          </view>
          <TfAction class="sheet-close" aria-label="关闭修改密码" :disabled="changingPassword" @click="closePasswordPopup">
            <uni-icons type="closeempty" size="20" color="#4E5969" />
          </TfAction>
        </view>

        <view class="sheet-form">
          <view class="field-group">
            <text class="field-label">当前密码</text>
            <view
              class="field-box"
              :class="{
                'is-focused': focusedField === 'oldPassword',
                'is-error': Boolean(passwordErrors.oldPassword)
              }"
            >
              <uni-icons type="locked" size="19" color="#86909C" />
              <input
                class="field-input old-password-input"
                v-model="passwordForm.oldPassword"
                type="text"
                :password="!showOldPassword"
                maxlength="20"
                placeholder="请输入当前密码"
                placeholder-class="field-placeholder"
                confirm-type="next"
                :disabled="changingPassword"
                @focus="focusedField = 'oldPassword'"
                @blur="focusedField = ''"
                @input="clearPasswordError('oldPassword')"
              />
              <view class="field-action" @click="showOldPassword = !showOldPassword">
                <uni-icons
                  :type="showOldPassword ? 'eye' : 'eye-slash'"
                  size="20"
                  color="#86909C"
                />
              </view>
            </view>
            <text v-if="passwordErrors.oldPassword" class="field-error">
              {{ passwordErrors.oldPassword }}
            </text>
          </view>

          <view class="field-group">
            <text class="field-label">新密码</text>
            <view
              class="field-box"
              :class="{
                'is-focused': focusedField === 'newPassword',
                'is-error': Boolean(passwordErrors.newPassword)
              }"
            >
              <uni-icons type="locked" size="19" color="#86909C" />
              <input
                class="field-input new-password-input"
                v-model="passwordForm.newPassword"
                type="text"
                :password="!showNewPassword"
                maxlength="20"
                placeholder="请输入 6~20 位新密码"
                placeholder-class="field-placeholder"
                confirm-type="next"
                :disabled="changingPassword"
                @focus="focusedField = 'newPassword'"
                @blur="focusedField = ''"
                @input="clearPasswordError('newPassword')"
              />
              <view class="field-action" @click="showNewPassword = !showNewPassword">
                <uni-icons
                  :type="showNewPassword ? 'eye' : 'eye-slash'"
                  size="20"
                  color="#86909C"
                />
              </view>
            </view>
            <text v-if="passwordErrors.newPassword" class="field-error">
              {{ passwordErrors.newPassword }}
            </text>
          </view>

          <view class="field-group">
            <text class="field-label">确认新密码</text>
            <view
              class="field-box"
              :class="{
                'is-focused': focusedField === 'confirmPassword',
                'is-error': Boolean(passwordErrors.confirmPassword)
              }"
            >
              <uni-icons type="locked" size="19" color="#86909C" />
              <input
                class="field-input confirm-password-input"
                v-model="passwordForm.confirmPassword"
                type="text"
                :password="!showConfirmPassword"
                maxlength="20"
                placeholder="请再次输入新密码"
                placeholder-class="field-placeholder"
                confirm-type="done"
                :disabled="changingPassword"
                @focus="focusedField = 'confirmPassword'"
                @blur="focusedField = ''"
                @input="clearPasswordError('confirmPassword')"
                @confirm="submitPassword"
              />
              <view class="field-action" @click="showConfirmPassword = !showConfirmPassword">
                <uni-icons
                  :type="showConfirmPassword ? 'eye' : 'eye-slash'"
                  size="20"
                  color="#86909C"
                />
              </view>
            </view>
            <text v-if="passwordErrors.confirmPassword" class="field-error">
              {{ passwordErrors.confirmPassword }}
            </text>
          </view>
        </view>

        <view class="sheet-actions">
          <TfAction class="tf-btn tf-btn-plain sheet-btn" :disabled="changingPassword" @click="closePasswordPopup">取消</TfAction>
          <TfAction class="tf-btn tf-btn-primary sheet-btn" :disabled="changingPassword" @click="submitPassword">
            {{ changingPassword ? '提交中…' : '确认修改' }}
          </TfAction>
        </view>
      </view>
    </uni-popup>
  </view>
</template>

<script setup>
import { useSettingsStore } from '../../store/settings'
import { computed, reactive, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { logout } from '../../api/auth'
import { changePassword, getProfile } from '../../api/user'
import { useUserStore } from '../../store/user'
import CategoryManager from '../../components/CategoryManager.vue'
import ProfileEditor from '../../components/ProfileEditor.vue'

const userStore = useUserStore()
const settings = useSettingsStore()
const reminderOptions = [{ key: 'reminderEnabled', label: '提醒总开关' }, { key: 'todayReminderEnabled', label: '今日任务提醒' }, { key: 'dueSoonReminderEnabled', label: '即将到期提醒' }, { key: 'overdueReminderEnabled', label: '逾期提醒' }]
const taskViews = [{ value: 'LIST', label: '列表' }, { value: 'BOARD', label: '看板' }]
const categoryManager = ref(null)
const profileEditor = ref(null)
const loading = ref(false)
const loggingOut = ref(false)

const passwordPopup = ref(null)
const changingPassword = ref(false)
const focusedField = ref('')
const showOldPassword = ref(false)
const showNewPassword = ref(false)
const showConfirmPassword = ref(false)

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const passwordErrors = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const user = computed(() => userStore.user)
const avatarUrl = computed(() => (user.value && user.value.avatar) || '/static/avatars/default.png')
const displayNickname = computed(
  () => (user.value && (user.value.nickname || user.value.username)) || 'TaskFlow 用户'
)
const roleLabel = computed(() => (user.value && user.value.role === 'ADMIN' ? '管理员' : '普通用户'))
const statusLabel = computed(() => {
  if (!user.value) {
    return '--'
  }
  return user.value.status === 1 ? '正常' : '已禁用'
})
const joinDate = computed(() => {
  const createTime = user.value && user.value.createTime
  return createTime ? String(createTime).slice(0, 10) : '--'
})

onShow(() => {
  if (!userStore.token) {
    uni.reLaunch({ url: '/pages/login/index' })
    return
  }
  loadProfile()
  settings.load(true)
})

async function loadProfile() {
  if (loading.value || !userStore.token) {
    return
  }
  loading.value = true
  const initialUser = userStore.user
  try {
    const profile = await getProfile()
    if (userStore.user === initialUser) userStore.setUser(profile)
  } catch (error) {
    // 请求层已统一 Toast；401 会自动清理登录态并回到登录页
  } finally {
    loading.value = false
  }
}

function goStatistics() {
  uni.navigateTo({ url: '/pages/statistics/index' })
}

function goAdminStatistics() {
  uni.navigateTo({ url: '/pages/admin/statistics' })
}

function goAdminUsers() {
  uni.navigateTo({ url: '/pages/admin/users' })
}

function clearPasswordError(field) {
  passwordErrors[field] = ''
}

function clearPasswordErrors() {
  passwordErrors.oldPassword = ''
  passwordErrors.newPassword = ''
  passwordErrors.confirmPassword = ''
}

function openPasswordPopup() {
  passwordForm.oldPassword = ''
  passwordForm.newPassword = ''
  passwordForm.confirmPassword = ''
  clearPasswordErrors()
  focusedField.value = ''
  showOldPassword.value = false
  showNewPassword.value = false
  showConfirmPassword.value = false
  passwordPopup.value?.open()
}

function closePasswordPopup() {
  if (changingPassword.value) {
    return
  }
  focusedField.value = ''
  passwordPopup.value?.close()
}

function validatePasswordForm() {
  clearPasswordErrors()
  let valid = true
  const { oldPassword, newPassword, confirmPassword } = passwordForm

  if (!oldPassword) {
    passwordErrors.oldPassword = '请输入当前密码'
    valid = false
  } else if (oldPassword.length < 6 || oldPassword.length > 20 || !oldPassword.trim()) {
    passwordErrors.oldPassword = '当前密码需为 6~20 位'
    valid = false
  }

  if (!newPassword) {
    passwordErrors.newPassword = '请输入新密码'
    valid = false
  } else if (newPassword.length < 6 || newPassword.length > 20 || !newPassword.trim()) {
    passwordErrors.newPassword = '新密码需为 6~20 位'
    valid = false
  } else if (newPassword === oldPassword) {
    passwordErrors.newPassword = '新密码不能与当前密码相同'
    valid = false
  }

  if (!confirmPassword) {
    passwordErrors.confirmPassword = '请再次输入新密码'
    valid = false
  } else if (confirmPassword !== newPassword) {
    passwordErrors.confirmPassword = '两次输入的新密码不一致'
    valid = false
  }

  return valid
}

async function submitPassword() {
  if (changingPassword.value || !validatePasswordForm()) {
    return
  }
  changingPassword.value = true
  try {
    await changePassword({
      oldPassword: passwordForm.oldPassword,
      newPassword: passwordForm.newPassword
    })
    focusedField.value = ''
    passwordPopup.value?.close()
    userStore.clearLogin()
    uni.showToast({ title: '密码修改成功，请重新登录', icon: 'none', duration: 1800 })
    await new Promise((resolve) => setTimeout(resolve, 600))
    uni.reLaunch({ url: '/pages/login/index' })
  } catch (error) {
    // 请求层已统一 Toast（如旧密码错误）
  } finally {
    changingPassword.value = false
  }
}

function handleLogout() {
  if (loggingOut.value) {
    return
  }
  uni.showModal({
    title: '退出登录',
    content: '退出后需要重新登录才能继续使用',
    confirmText: '退出',
    cancelText: '取消',
    confirmColor: '#F53F3F',
    success: (result) => {
      if (result.confirm) {
        performLogout()
      }
    }
  })
}

async function performLogout() {
  loggingOut.value = true
  let redirectedByRequest = false
  try {
    await logout()
  } catch (error) {
    if (error && error.statusCode === 401) {
      redirectedByRequest = true
    }
  } finally {
    userStore.clearLogin()
    loggingOut.value = false
  }
  if (!redirectedByRequest) {
    uni.reLaunch({ url: '/pages/login/index' })
  }
}
</script>

<style scoped>
.settings-row { justify-content: space-between; font-size: 27rpx; border-bottom: 1rpx solid #f0f2f5; }
.settings-disabled { opacity: 0.45; }
.settings-view { display: flex; align-items: center; justify-content: space-between; padding: 26rpx 0; gap: 12rpx; font-size: 27rpx; }
.settings-view { flex-wrap: wrap; }
.settings-view .tf-segments .tf-action { padding-inline: 12px; }
.settings-hint,.settings-retry { display: block; padding: 14rpx 0; font-size: 23rpx; color: #86909c; line-height: 1.6; }
.settings-retry { color: #d97706; }
.profile-page {
  padding: 28rpx 32rpx 64rpx;
}

.hero-card {
  position: relative;
  overflow: hidden;
  padding: 36rpx 34rpx 28rpx;
  color: #ffffff;
  background: linear-gradient(125deg, #084875 0%, #006db8 60%, var(--tf-cobalt-blue) 100%);
  border-radius: 36rpx;
  box-shadow: 0 22rpx 44rpx rgba(3, 141, 236, 0.28);
}

.hero-circle {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.circle-one {
  top: -150rpx;
  right: -110rpx;
  width: 380rpx;
  height: 380rpx;
  background-color: rgba(255, 255, 255, 0.13);
}

.circle-two {
  right: 120rpx;
  bottom: -190rpx;
  width: 320rpx;
  height: 320rpx;
  background-color: rgba(255, 255, 255, 0.08);
}

.hero-content {
  position: relative;
  z-index: 1;
}

.hero-main {
  display: flex;
  align-items: center;
}

.avatar-ring {
  flex-shrink: 0;
  width: 132rpx;
  height: 132rpx;
  padding: 6rpx;
  margin-right: 26rpx;
  background-color: rgba(255, 255, 255, 0.32);
  border-radius: 50%;
}

.avatar-image {
  width: 100%;
  height: 100%;
  background-color: #ffffff;
  border-radius: 50%;
}

.hero-copy {
  flex: 1;
  min-width: 0;
}

.name-line {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
}

.nickname {
  max-width: 360rpx;
  overflow: hidden;
  color: #ffffff;
  font-size: 40rpx;
  font-weight: 700;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-chip {
  margin-left: 14rpx;
  padding: 4rpx 16rpx;
  color: #ffffff;
  font-size: 21rpx;
  font-weight: 500;
  line-height: 1.5;
  background-color: rgba(255, 255, 255, 0.2);
  border: 1rpx solid rgba(255, 255, 255, 0.32);
  border-radius: 999rpx;
}

.account-name {
  display: block;
  margin-top: 6rpx;
  color: rgba(255, 255, 255, 0.82);
  font-size: 25rpx;
}

.status-line {
  display: flex;
  align-items: center;
  margin-top: 12rpx;
  color: rgba(255, 255, 255, 0.86);
  font-size: 23rpx;
}

.status-dot {
  width: 12rpx;
  height: 12rpx;
  margin-right: 10rpx;
  background-color: #7bf0a8;
  border-radius: 50%;
  box-shadow: 0 0 0 5rpx rgba(123, 240, 168, 0.18);
}

.status-dot.is-disabled {
  background-color: #ffd08a;
  box-shadow: 0 0 0 5rpx rgba(255, 208, 138, 0.18);
}

.hero-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 30rpx;
  padding-top: 24rpx;
  border-top: 1rpx solid rgba(255, 255, 255, 0.2);
}

.meta-block {
  display: flex;
  flex-direction: column;
}

.meta-label {
  color: rgba(255, 255, 255, 0.7);
  font-size: 22rpx;
}

.meta-value {
  margin-top: 4rpx;
  color: #ffffff;
  font-size: 27rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
}

.refresh-btn {
  display: flex;
  align-items: center;
  height: 60rpx;
  padding: 0 22rpx;
  color: #ffffff;
  font-size: 23rpx;
  background-color: rgba(255, 255, 255, 0.18);
  border-radius: 999rpx;
}

.refresh-btn text {
  margin-left: 8rpx;
}

.hero-card .refresh-btn { min-height: 38px; background: rgba(0, 49, 93, .38); }

.empty-card {
  display: flex;
  align-items: center;
  justify-content: center;
  margin-top: 24rpx;
  padding: 28rpx;
  color: #86909c;
  font-size: 26rpx;
}

.empty-card text {
  margin-left: 10rpx;
}

.section-block {
  margin-top: 34rpx;
}

.section-title {
  display: block;
  margin-bottom: 16rpx;
  padding-left: 8rpx;
  color: #4e5969;
  font-size: 26rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
}

.menu-card {
  padding: 6rpx 26rpx;
}

.menu-row {
  display: flex;
  align-items: center;
  min-height: 116rpx;
  padding: 18rpx 0;
}

.menu-row:active {
  opacity: 0.72;
}

.menu-icon {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 68rpx;
  height: 68rpx;
  margin-right: 20rpx;
  border-radius: 20rpx;
}

.icon-blue {
  background-color: #eef3ff;
}

.icon-amber {
  background-color: #fff4e8;
}

.icon-red {
  background-color: #fff1f0;
}

.menu-copy {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.menu-title {
  color: #1d2129;
  font-size: 29rpx;
  font-weight: 600;
  line-height: 1.35;
}

.menu-title.is-danger {
  color: #f53f3f;
}

.menu-desc {
  margin-top: 4px;
  color: var(--tf-muted);
  font-size: 13px;
  line-height: 1.4;
}

.menu-card .tf-action.menu-row { display: flex; width: 100%; gap: 0; text-align: left; white-space: normal; }
.menu-row + .menu-row { border-top: 1px solid var(--tf-line); border-radius: 0; }

.power-icon {
  position: relative;
  width: 28rpx;
  height: 28rpx;
  border: 4rpx solid #f53f3f;
  border-top-color: transparent;
  border-radius: 50%;
}

.power-icon::after {
  position: absolute;
  top: -12rpx;
  left: 50%;
  width: 4rpx;
  height: 18rpx;
  margin-left: -2rpx;
  background-color: #f53f3f;
  border-radius: 4rpx;
  content: '';
}


.version-text {
  display: block;
  margin-top: 44rpx;
  color: #a7b0bf;
  font-size: 22rpx;
  text-align: center;
  letter-spacing: 1rpx;
}

.sheet {
  width: 100%;
  padding: 36rpx 34rpx 34rpx;
  background-color: #ffffff;
}

.sheet-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.sheet-title {
  display: block;
  color: #1d2129;
  font-size: 34rpx;
  font-weight: 700;
  line-height: 1.35;
}

.sheet-subtitle {
  display: block;
  margin-top: 8rpx;
  padding-right: 24rpx;
  color: #86909c;
  font-size: 23rpx;
  line-height: 1.45;
}

.sheet-close {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 60rpx;
  height: 60rpx;
  background-color: #f2f8fd;
  border-radius: 50%;
}

.sheet-form {
  margin-top: 32rpx;
}

.field-group {
  margin-bottom: 24rpx;
}

.field-label {
  display: block;
  margin-bottom: 12rpx;
  padding-left: 4rpx;
  color: #4e5969;
  font-size: 26rpx;
  font-weight: 600;
}

.field-box {
  display: flex;
  align-items: center;
  height: 90rpx;
  padding: 0 24rpx;
  background-color: #f6f8fc;
  border: 2rpx solid #edf0f6;
  border-radius: 22rpx;
  transition: border-color 0.2s ease, background-color 0.2s ease, box-shadow 0.2s ease;
}

.field-box.is-focused {
  background-color: #ffffff;
  border-color: #038dec;
  box-shadow: 0 0 0 6rpx rgba(3, 141, 236, 0.08);
}

.field-box.is-error {
  background-color: #fff8f8;
  border-color: #f53f3f;
}

.field-input {
  flex: 1;
  height: 100%;
  margin-left: 16rpx;
  color: #1d2129;
  font-size: 29rpx;
  background-color: transparent;
}

.field-action {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 60rpx;
  height: 60rpx;
  margin-right: -10rpx;
}

.field-error {
  display: block;
  margin-top: 10rpx;
  padding-left: 6rpx;
  color: #f53f3f;
  font-size: 24rpx;
  line-height: 1.4;
}

.sheet-actions {
  display: flex;
  gap: 20rpx;
  margin-top: 36rpx;
}

.sheet-btn {
  flex: 1;
  height: 88rpx;
  border-radius: 22rpx;
}

@media screen and (min-width: 768px) {
  .profile-page { padding: 32px 28px 56px; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); align-content: start; align-items: start; gap: 24px; }
  .hero-card, .empty-card, .version-text { grid-column: 1 / -1; }
  .section-block, .version-text { margin-top: 0; }
  .preferences { grid-column: 2; grid-row: 2 / span 2; }
  .empty-card ~ .preferences { grid-row: 3 / span 2; }
  .hero-card { padding: 28px 34px; box-shadow: var(--tf-shadow); }
  .section-title { font-size: 16px; color: var(--tf-ink); }
  .menu-card { padding-left: 22px; padding-right: 22px; }
  .menu-row { min-height: 70px; }
  .menu-row:not(.settings-row), .refresh-btn { cursor: pointer; }
  .menu-row:not(.settings-row):hover .menu-title:not(.is-danger) { color: var(--tf-cobalt-deep); }
  .sheet { max-width: 620px; margin: auto; }
}
</style>
