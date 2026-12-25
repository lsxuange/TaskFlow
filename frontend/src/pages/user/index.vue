<template>
  <AppHeader />
  <div class="profile-page tf-page">
    <div class="hero-card">
      <div class="hero-circle circle-one"></div>
      <div class="hero-circle circle-two"></div>
      <div class="hero-content">
        <div class="hero-main">
          <div class="avatar-ring">
            <img class="avatar-image" :src="avatarUrl" alt="" />
          </div>
          <div class="hero-copy">
            <div class="name-line">
              <span class="nickname">{{ displayNickname }}</span>
              <span class="role-chip">{{ roleLabel }}</span>
            </div>
            <span class="account-name">@{{ user?.username || '--' }}</span>
            <div class="status-line">
              <div
                class="status-dot"
                :class="{ 'is-disabled': user && user.status !== 1 }"
              ></div>
              <span>账号状态 · {{ statusLabel }}</span>
            </div>
          </div>
        </div>

        <div class="hero-footer">
          <div class="meta-block">
            <span class="meta-label">注册时间</span>
            <span class="meta-value">{{ joinDate }}</span>
          </div>
          <TfAction class="refresh-btn" :disabled="loading" @click="loadProfile">
            <TfIcon type="refreshempty" size="16" color="#FFFFFF" />
            <span>{{ loading ? '加载中' : '刷新资料' }}</span>
          </TfAction>
        </div>
      </div>
    </div>

    <div v-if="!user && !loading" class="empty-card tf-card" @click="loadProfile">
      <TfIcon type="info" size="22" color="#86909C" />
      <span>资料加载失败，点击重试</span>
    </div>

    <div class="section-block">
      <span class="section-title">快捷入口</span>
      <div class="menu-card tf-card">
        <TfAction class="menu-row" @click="profileEditor.open()">
          <div class="menu-icon icon-blue"><TfIcon type="person" size="20" color="#038DEC" /></div>
          <div class="menu-copy"><span class="menu-title">修改昵称</span><span class="menu-desc">设置你的个人昵称</span></div>
          <TfIcon type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction class="menu-row" @click="categoryManager.open()">
          <div class="menu-icon icon-blue"><TfIcon type="list" size="20" color="#038DEC" /></div>
          <div class="menu-copy"><span class="menu-title">分类管理</span><span class="menu-desc">维护任务分类、颜色与排序</span></div>
          <TfIcon type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction class="menu-row" @click="goStatistics">
          <div class="menu-icon icon-blue"><TfIcon type="bars" size="20" color="#038DEC" /></div>
          <div class="menu-copy"><span class="menu-title">数据统计</span><span class="menu-desc">查看完成率、趋势与复盘概览</span></div>
          <TfIcon type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction v-if="userStore.isAdmin" class="menu-row" @click="goAdminUsers">
          <div class="menu-icon icon-amber"><TfIcon type="staff" size="20" color="#995900" /></div>
          <div class="menu-copy"><span class="menu-title">用户管理</span><span class="menu-desc">查询用户资料与管理账号状态</span></div>
          <TfIcon type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction v-if="userStore.isAdmin" class="menu-row" @click="goAdminStatistics">
          <div class="menu-icon icon-amber"><TfIcon type="bars" size="20" color="#995900" /></div>
          <div class="menu-copy"><span class="menu-title">平台统计</span><span class="menu-desc">查看全平台用户、任务与复盘概览</span></div>
          <TfIcon type="right" size="16" color="#526e85" />
        </TfAction>
      </div>
    </div>

    <div class="section-block">
      <span class="section-title">账号与安全</span>
      <div class="menu-card tf-card">
        <TfAction class="menu-row" @click="openPasswordPopup">
          <div class="menu-icon icon-blue"><TfIcon type="locked" size="20" color="#038DEC" /></div>
          <div class="menu-copy">
            <span class="menu-title">修改密码</span>
            <span class="menu-desc">定期更换密码，保护账号安全</span>
          </div>
          <TfIcon type="right" size="16" color="#526e85" />
        </TfAction>
        <TfAction class="menu-row" :disabled="loggingOut" @click="handleLogout">
          <div class="menu-icon icon-red"><div class="power-icon" /></div>
          <div class="menu-copy">
            <span class="menu-title is-danger">{{ loggingOut ? '退出中…' : '退出登录' }}</span>
            <span class="menu-desc">退出后需要重新登录才能继续使用</span>
          </div>
          <TfIcon type="right" size="16" color="#526e85" />
        </TfAction>
      </div>
    </div>

    <div class="section-block preferences">
      <span class="section-title">提醒与偏好</span>
      <div class="menu-card tf-card">
        <span v-if="settings.loading" class="settings-hint">正在加载设置…</span>
        <div v-for="item in reminderOptions" :key="item.key" class="menu-row settings-row" :class="{ 'settings-disabled': !settings.loaded || settings.loading || (item.key !== 'reminderEnabled' && !settings.value.reminderEnabled) }">
          <span>{{ item.label }}</span>
          <ElSwitch :model-value="settings.value[item.key]" :aria-label="item.label" :disabled="!settings.loaded || settings.loading || (item.key !== 'reminderEnabled' && !settings.value.reminderEnabled)" @change="settings.change(item.key, $event)" />
        </div>
        <div class="settings-view">
          <span>默认任务视图</span>
          <div class="tf-segments" role="group" aria-label="默认任务视图">
            <TfAction v-for="item in taskViews" :key="item.value" :class="{ 'is-active': settings.value.defaultTaskView === item.value }"
              :aria-pressed="settings.value.defaultTaskView === item.value" :disabled="!settings.loaded || settings.loading"
              @click="settings.change('defaultTaskView', item.value)">{{ item.label }}</TfAction>
          </div>
        </div>
        <span v-if="settings.saving" class="settings-hint">正在保存…</span>
        <span v-if="settings.error" class="settings-retry" @click="settings.load(true)">{{ settings.error }} · 点击重新加载</span>
        <span class="settings-hint">关闭日期提醒不会影响任务完成通知；重新开启不会立即补发。</span>
      </div>
    </div>
    <span class="version-text">TaskFlow v1.0.0 · 把计划落到今天</span>
    <CategoryManager ref="categoryManager" />
    <ProfileEditor ref="profileEditor" />

    <TfPopup
      ref="passwordPopup"
      title="修改密码"
      background="#FFFFFF"
      radius="20px 20px 0 0"

      :dismissible="!changingPassword"
    >
      <div class="sheet">
        <div class="sheet-header">
          <div>
            <span class="sheet-title">修改密码</span>
            <span class="sheet-subtitle">修改成功后将清除登录状态，请使用新密码重新登录</span>
          </div>
          <TfAction class="sheet-close" aria-label="关闭修改密码" :disabled="changingPassword" @click="closePasswordPopup">
            <TfIcon type="closeempty" size="20" color="#4E5969" />
          </TfAction>
        </div>

        <div class="sheet-form">
          <div class="field-group">
            <span class="field-label">当前密码</span>
            <div
              class="field-box"
              :class="{
                'is-focused': focusedField === 'oldPassword',
                'is-error': Boolean(passwordErrors.oldPassword)
              }"
            >
              <TfIcon type="locked" size="19" color="#86909C" />
              <input
                class="field-input old-password-input"
                v-model="passwordForm.oldPassword"
                :type="showOldPassword ? 'text' : 'password'"
                maxlength="20"
                placeholder="请输入当前密码"

                enterkeyhint="next"
                :disabled="changingPassword"
                @focus="focusedField = 'oldPassword'"
                @blur="focusedField = ''"
                @input="clearPasswordError('oldPassword')"
              />
              <TfAction class="field-action" aria-label="切换密码可见性" @click="showOldPassword = !showOldPassword">
                <TfIcon
                  :type="showOldPassword ? 'eye' : 'eye-slash'"
                  size="20"
                  color="#86909C"
                />
              </TfAction>
            </div>
            <span v-if="passwordErrors.oldPassword" class="field-error">
              {{ passwordErrors.oldPassword }}
            </span>
          </div>

          <div class="field-group">
            <span class="field-label">新密码</span>
            <div
              class="field-box"
              :class="{
                'is-focused': focusedField === 'newPassword',
                'is-error': Boolean(passwordErrors.newPassword)
              }"
            >
              <TfIcon type="locked" size="19" color="#86909C" />
              <input
                class="field-input new-password-input"
                v-model="passwordForm.newPassword"
                :type="showNewPassword ? 'text' : 'password'"
                maxlength="20"
                placeholder="请输入 6~20 位新密码"

                enterkeyhint="next"
                :disabled="changingPassword"
                @focus="focusedField = 'newPassword'"
                @blur="focusedField = ''"
                @input="clearPasswordError('newPassword')"
              />
              <TfAction class="field-action" aria-label="切换密码可见性" @click="showNewPassword = !showNewPassword">
                <TfIcon
                  :type="showNewPassword ? 'eye' : 'eye-slash'"
                  size="20"
                  color="#86909C"
                />
              </TfAction>
            </div>
            <span v-if="passwordErrors.newPassword" class="field-error">
              {{ passwordErrors.newPassword }}
            </span>
          </div>

          <div class="field-group">
            <span class="field-label">确认新密码</span>
            <div
              class="field-box"
              :class="{
                'is-focused': focusedField === 'confirmPassword',
                'is-error': Boolean(passwordErrors.confirmPassword)
              }"
            >
              <TfIcon type="locked" size="19" color="#86909C" />
              <input
                class="field-input confirm-password-input"
                v-model="passwordForm.confirmPassword"
                :type="showConfirmPassword ? 'text' : 'password'"
                maxlength="20"
                placeholder="请再次输入新密码"

                enterkeyhint="done"
                :disabled="changingPassword"
                @focus="focusedField = 'confirmPassword'"
                @blur="focusedField = ''"
                @input="clearPasswordError('confirmPassword')"
                @keyup.enter="submitPassword"
              />
              <TfAction class="field-action" aria-label="切换密码可见性" @click="showConfirmPassword = !showConfirmPassword">
                <TfIcon
                  :type="showConfirmPassword ? 'eye' : 'eye-slash'"
                  size="20"
                  color="#86909C"
                />
              </TfAction>
            </div>
            <span v-if="passwordErrors.confirmPassword" class="field-error">
              {{ passwordErrors.confirmPassword }}
            </span>
          </div>
        </div>

        <div class="sheet-actions">
          <TfAction class="tf-btn tf-btn-plain sheet-btn" :disabled="changingPassword" @click="closePasswordPopup">取消</TfAction>
          <TfAction class="tf-btn tf-btn-primary sheet-btn" :disabled="changingPassword" @click="submitPassword">
            {{ changingPassword ? '提交中…' : '确认修改' }}
          </TfAction>
        </div>
      </div>
    </TfPopup>
  </div>
</template>

<script setup>
import TfPopup from '../../components/TfPopup.vue'
import { ElSwitch } from 'element-plus'
import { useRouter } from 'vue-router'
import { toast, confirmAction } from '../../utils/ui'
import { useSettingsStore } from '../../store/settings'
import { computed, reactive, ref, onActivated } from 'vue'
import { logout } from '../../api/auth'
import { changePassword, getProfile } from '../../api/user'
import { useUserStore } from '../../store/user'
import CategoryManager from '../../components/CategoryManager.vue'
import ProfileEditor from '../../components/ProfileEditor.vue'

const router = useRouter()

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

onActivated(() => {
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
  router.push('/pages/statistics/index')
}

function goAdminStatistics() {
  router.push('/pages/admin/statistics')
}

function goAdminUsers() {
  router.push('/pages/admin/users')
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
    toast('密码修改成功，请重新登录', 'info', 1800)
    router.replace('/pages/login/index')
  } catch (error) {
    // 请求层已统一 Toast（如旧密码错误）
  } finally {
    changingPassword.value = false
  }
}

async function handleLogout() {
  if (loggingOut.value) return
  if (await confirmAction('退出登录', '退出后需要重新登录才能继续使用', '退出')) await performLogout()
}

async function performLogout() {
  loggingOut.value = true
  const token = userStore.token
  try {
    await logout()
  } catch {
    // Also sign out locally if the server cannot be reached.
  } finally {
    loggingOut.value = false
    if (userStore.token === token) {
      userStore.clearLogin()
      router.replace('/pages/login/index')
    }
  }
}
</script>

<style scoped>
.settings-row { justify-content: space-between; font-size: 0.84375rem; border-bottom: 0.03125rem solid #f0f2f5; }
.settings-disabled { opacity: 0.45; }
.settings-view { display: flex; align-items: center; justify-content: space-between; padding: 0.8125rem 0; gap: 0.375rem; font-size: 0.84375rem; }
.settings-view { flex-wrap: wrap; }
.settings-view .tf-segments .tf-action { padding-inline: 12px; }
.settings-hint,.settings-retry { display: block; padding: 0.4375rem 0; font-size: 0.71875rem; color: #86909c; line-height: 1.6; }
.settings-retry { color: #d97706; }
.profile-page {
  padding: 0.875rem 1rem 2rem;
}

.hero-card {
  position: relative;
  overflow: hidden;
  padding: 1.125rem 1.0625rem 0.875rem;
  color: #ffffff;
  background: linear-gradient(125deg, #084875 0%, #006db8 60%, var(--tf-cobalt-blue) 100%);
  border-radius: 1.125rem;
  box-shadow: 0 0.6875rem 1.375rem rgba(3, 141, 236, 0.28);
}

.hero-circle {
  position: absolute;
  border-radius: 50%;
  pointer-events: none;
}

.circle-one {
  top: -4.6875rem;
  right: -3.4375rem;
  width: 11.875rem;
  height: 11.875rem;
  background-color: rgba(255, 255, 255, 0.13);
}

.circle-two {
  right: 3.75rem;
  bottom: -5.9375rem;
  width: 10rem;
  height: 10rem;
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
  width: 4.125rem;
  height: 4.125rem;
  padding: 0.1875rem;
  margin-right: 0.8125rem;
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
  max-width: 11.25rem;
  overflow: hidden;
  color: #ffffff;
  font-size: 1.25rem;
  font-weight: 700;
  line-height: 1.3;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-chip {
  margin-left: 0.4375rem;
  padding: 0.125rem 0.5rem;
  color: #ffffff;
  font-size: 0.65625rem;
  font-weight: 500;
  line-height: 1.5;
  background-color: rgba(255, 255, 255, 0.2);
  border: 0.03125rem solid rgba(255, 255, 255, 0.32);
  border-radius: 31.2188rem;
}

.account-name {
  display: block;
  margin-top: 0.1875rem;
  color: rgba(255, 255, 255, 0.82);
  font-size: 0.78125rem;
}

.status-line {
  display: flex;
  align-items: center;
  margin-top: 0.375rem;
  color: rgba(255, 255, 255, 0.86);
  font-size: 0.71875rem;
}

.status-dot {
  width: 0.375rem;
  height: 0.375rem;
  margin-right: 0.3125rem;
  background-color: #7bf0a8;
  border-radius: 50%;
  box-shadow: 0 0 0 0.15625rem rgba(123, 240, 168, 0.18);
}

.status-dot.is-disabled {
  background-color: #ffd08a;
  box-shadow: 0 0 0 0.15625rem rgba(255, 208, 138, 0.18);
}

.hero-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 0.9375rem;
  padding-top: 0.75rem;
  border-top: 0.03125rem solid rgba(255, 255, 255, 0.2);
}

.meta-block {
  display: flex;
  flex-direction: column;
}

.meta-label {
  color: rgba(255, 255, 255, 0.7);
  font-size: 0.6875rem;
}

.meta-value {
  margin-top: 0.125rem;
  color: #ffffff;
  font-size: 0.84375rem;
  font-weight: 600;
  letter-spacing: 0.03125rem;
}

.refresh-btn {
  display: flex;
  align-items: center;
  height: 1.875rem;
  padding: 0 0.6875rem;
  color: #ffffff;
  font-size: 0.71875rem;
  background-color: rgba(255, 255, 255, 0.18);
  border-radius: 31.2188rem;
}

.refresh-btn span {
  margin-left: 0.25rem;
}

.hero-card .refresh-btn { min-height: 38px; background: rgba(0, 49, 93, .38); }

.empty-card {
  display: flex;
  align-items: center;
  justify-content: center;
  margin-top: 0.75rem;
  padding: 0.875rem;
  color: #86909c;
  font-size: 0.8125rem;
}

.empty-card span {
  margin-left: 0.3125rem;
}

.section-block {
  margin-top: 1.0625rem;
}

.section-title {
  display: block;
  margin-bottom: 0.5rem;
  padding-left: 0.25rem;
  color: #4e5969;
  font-size: 0.8125rem;
  font-weight: 600;
  letter-spacing: 0.03125rem;
}

.menu-card {
  padding: 0.1875rem 0.8125rem;
}

.menu-row {
  display: flex;
  align-items: center;
  min-height: 3.625rem;
  padding: 0.5625rem 0;
}

.menu-row:active {
  opacity: 0.72;
}

.menu-icon {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 2.125rem;
  height: 2.125rem;
  margin-right: 0.625rem;
  border-radius: 0.625rem;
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
  font-size: 0.90625rem;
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
  width: 0.875rem;
  height: 0.875rem;
  border: 0.125rem solid #f53f3f;
  border-top-color: transparent;
  border-radius: 50%;
}

.power-icon::after {
  position: absolute;
  top: -0.375rem;
  left: 50%;
  width: 0.125rem;
  height: 0.5625rem;
  margin-left: -0.0625rem;
  background-color: #f53f3f;
  border-radius: 0.125rem;
  content: '';
}

.version-text {
  display: block;
  margin-top: 1.375rem;
  color: #a7b0bf;
  font-size: 0.6875rem;
  text-align: center;
  letter-spacing: 0.03125rem;
}

.sheet {
  width: 100%;
  padding: 1.125rem 1.0625rem 1.0625rem;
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
  font-size: 1.0625rem;
  font-weight: 700;
  line-height: 1.35;
}

.sheet-subtitle {
  display: block;
  margin-top: 0.25rem;
  padding-right: 0.75rem;
  color: #86909c;
  font-size: 0.71875rem;
  line-height: 1.45;
}

.sheet-close {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 1.875rem;
  height: 1.875rem;
  background-color: #f2f8fd;
  border-radius: 50%;
}

.sheet-form {
  margin-top: 1rem;
}

.field-group {
  margin-bottom: 0.75rem;
}

.field-label {
  display: block;
  margin-bottom: 0.375rem;
  padding-left: 0.125rem;
  color: #4e5969;
  font-size: 0.8125rem;
  font-weight: 600;
}

.field-box {
  display: flex;
  align-items: center;
  height: 2.8125rem;
  padding: 0 0.75rem;
  background-color: #f6f8fc;
  border: 0.0625rem solid #edf0f6;
  border-radius: 0.6875rem;
  transition: border-color 0.2s ease, background-color 0.2s ease, box-shadow 0.2s ease;
}

.field-box.is-focused {
  background-color: #ffffff;
  border-color: #038dec;
  box-shadow: 0 0 0 0.1875rem rgba(3, 141, 236, 0.08);
}

.field-box.is-error {
  background-color: #fff8f8;
  border-color: #f53f3f;
}

.field-input {
  flex: 1;
  height: 100%;
  margin-left: 0.5rem;
  color: #1d2129;
  font-size: 0.90625rem;
  background-color: transparent;
}

.field-action {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 1.875rem;
  height: 1.875rem;
  margin-right: -0.3125rem;
}

.field-error {
  display: block;
  margin-top: 0.3125rem;
  padding-left: 0.1875rem;
  color: #f53f3f;
  font-size: 0.75rem;
  line-height: 1.4;
}

.sheet-actions {
  display: flex;
  gap: 0.625rem;
  margin-top: 1.125rem;
}

.sheet-btn {
  flex: 1;
  height: 2.75rem;
  border-radius: 0.6875rem;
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
