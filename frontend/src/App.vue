<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'
import { Armchair, Clapperboard, LogOut, Ticket, UserRound } from 'lucide-vue-next'
import LoginModal from './components/LoginModal.vue'
import ToastStack from './components/ToastStack.vue'
import { useAuthStore } from './stores/auth'
import { useUiStore } from './stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const route = useRoute()

const canOperate = computed(() =>
  auth.user?.roles.includes('CINEMA_ADMIN') ?? false,
)

onMounted(() => {
  if (auth.token) auth.fetchMe()
})

function logout() {
  auth.logout()
  ui.toast('已退出登录', 'neutral')
}
</script>

<template>
  <div class="app-shell">
    <header class="site-header">
      <div class="header-inner">
        <RouterLink to="/" class="brand" aria-label="幕间首页">
          <span class="brand-mark"><Ticket :size="20" :stroke-width="2.2" /></span>
          <span class="brand-name">幕间</span>
          <span class="brand-sub">CURTAIN</span>
        </RouterLink>

        <nav class="main-nav" aria-label="主导航">
          <RouterLink to="/" :class="{ active: route.path === '/' }">正在热映</RouterLink>
          <RouterLink
            v-if="auth.isLoggedIn"
            to="/account"
            :class="{ active: route.path === '/account' }"
          >
            我的票夹
          </RouterLink>
          <RouterLink to="/reviews" :class="{ active: route.path === '/reviews' }">
            观影口碑
          </RouterLink>
          <RouterLink
            v-if="canOperate"
            to="/ops"
            :class="{ active: route.path === '/ops' }"
          >
            影院工作台
          </RouterLink>
        </nav>

        <div class="header-actions">
          <button v-if="!auth.isLoggedIn" class="btn btn-ghost btn-sm" @click="ui.openLogin()">
            <UserRound :size="16" />
            登录
          </button>
          <div v-else class="user-menu">
            <RouterLink to="/account" class="user-chip">
              <span class="user-avatar">{{ auth.user?.nickname.slice(0, 1) }}</span>
              <span class="user-name">{{ auth.user?.nickname }}</span>
            </RouterLink>
            <button class="icon-btn" title="退出登录" aria-label="退出登录" @click="logout">
              <LogOut :size="17" />
            </button>
          </div>
        </div>
      </div>
    </header>

    <main>
      <RouterView />
    </main>

    <footer class="site-footer">
      <div class="footer-inner">
        <div class="footer-brand">
          <span class="brand-mark"><Clapperboard :size="19" /></span>
          <div>
            <strong>幕间</strong>
            <span>多影院在线选座购票</span>
          </div>
        </div>
        <div class="footer-note">
          <Armchair :size="16" />
          <span>演示项目 · 模拟支付 · 不产生真实交易</span>
        </div>
      </div>
    </footer>

    <LoginModal />
    <ToastStack />
  </div>
</template>
