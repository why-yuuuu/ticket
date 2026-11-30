<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { Eye, EyeOff, LoaderCircle, LockKeyhole, Phone, X } from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const mode = ref<'login' | 'register'>('login')
const loading = ref(false)
const demoLoading = ref('')
const showPassword = ref(false)
const error = ref('')
const demoLoginEnabled = ref(false)
const form = reactive({
  phone: '13800000001',
  password: '',
  nickname: '',
})

const demoAccounts = [
  { phone: '13800000001', title: '观众', hint: '浏览、选座、购票' },
  { phone: '13800000002', title: '影院运营', hint: '影院数据、订单、核销' },
]

watch(
  () => ui.loginOpen,
  async (open) => {
    if (open) {
      error.value = ''
      loading.value = false
      demoLoading.value = ''
      try {
        demoLoginEnabled.value = (await api.authCapabilities()).demoLoginEnabled
      } catch {
        demoLoginEnabled.value = false
      }
    }
  },
)

async function submit() {
  error.value = ''
  loading.value = true
  try {
    const user =
      mode.value === 'login'
        ? await auth.login(form.phone, form.password)
        : await auth.register(form.phone, form.password, form.nickname)
    ui.closeLogin()
    ui.toast(`欢迎回来，${user.nickname}`, 'success')
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function quickLogin(phone: string) {
  error.value = ''
  demoLoading.value = phone
  form.phone = phone
  mode.value = 'login'
  try {
    const result = await api.demoLogin(phone)
    auth.setSession(result.token, result.user)
    ui.closeLogin()
    ui.toast(`欢迎回来，${result.user.nickname}`, 'success')
  } catch (err) {
    error.value = apiError(err)
  } finally {
    demoLoading.value = ''
  }
}
</script>

<template>
  <Transition name="modal">
    <div v-if="ui.loginOpen" class="modal-backdrop" @click.self="ui.closeLogin()">
      <section class="login-modal" role="dialog" aria-modal="true" aria-label="登录幕间">
        <button class="modal-close icon-btn" aria-label="关闭" @click="ui.closeLogin()">
          <X :size="19" />
        </button>

        <div class="login-head">
          <span class="brand-mark"><LockKeyhole :size="19" /></span>
          <p>{{ mode === 'login' ? '继续你的观影计划' : '创建一张新的观影通行证' }}</p>
          <h2>{{ mode === 'login' ? '登录幕间' : '注册账号' }}</h2>
        </div>

        <form class="login-form" @submit.prevent="submit">
          <label v-if="mode === 'register'" class="field">
            <span>昵称</span>
            <input v-model.trim="form.nickname" required maxlength="30" placeholder="怎么称呼你" />
          </label>
          <label class="field">
            <span>手机号</span>
            <div class="input-with-icon">
              <Phone :size="16" />
              <input
                v-model.trim="form.phone"
                required
                inputmode="tel"
                pattern="1[0-9]{10}"
                maxlength="11"
                placeholder="11 位手机号"
              />
            </div>
          </label>
          <label class="field">
            <span>密码</span>
            <div class="input-with-icon">
              <LockKeyhole :size="16" />
              <input
                v-model="form.password"
                required
                :type="showPassword ? 'text' : 'password'"
                minlength="8"
                maxlength="72"
                placeholder="至少 8 位"
              />
              <button
                type="button"
                class="input-action"
                :aria-label="showPassword ? '隐藏密码' : '显示密码'"
                @click="showPassword = !showPassword"
              >
                <EyeOff v-if="showPassword" :size="16" />
                <Eye v-else :size="16" />
              </button>
            </div>
          </label>

          <p v-if="error" class="form-error">{{ error }}</p>
          <button class="btn btn-primary btn-block" :disabled="loading" type="submit">
            <LoaderCircle v-if="loading" class="spin" :size="17" />
            {{ loading ? '处理中' : mode === 'login' ? '登录' : '注册并登录' }}
          </button>
        </form>

        <template v-if="mode === 'login' && demoLoginEnabled">
          <div class="demo-divider"><span>演示账号</span></div>
          <div class="demo-grid">
            <button
              v-for="account in demoAccounts"
              :key="account.phone"
              class="demo-account"
              :disabled="loading || Boolean(demoLoading)"
              @click="quickLogin(account.phone)"
            >
              <span class="demo-role">{{ account.title }}</span>
              <span class="demo-hint">
                {{ demoLoading === account.phone ? '正在进入...' : account.hint }}
              </span>
            </button>
          </div>
          <p class="demo-note">本地演示模式，一键进入；不保存真实账号密码</p>
        </template>

        <button class="text-switch" @click="mode = mode === 'login' ? 'register' : 'login'">
          {{ mode === 'login' ? '还没有账号？立即注册' : '已有账号？返回登录' }}
        </button>
      </section>
    </div>
  </Transition>
</template>
