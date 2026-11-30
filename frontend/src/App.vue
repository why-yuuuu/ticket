<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  CalendarDays,
  ChevronDown,
  Clapperboard,
  LogOut,
  MapPin,
  PanelLeftClose,
  Search,
  Ticket,
  UserRound,
} from 'lucide-vue-next'
import BottomNav from './components/BottomNav.vue'
import LoginModal from './components/LoginModal.vue'
import ToastStack from './components/ToastStack.vue'
import { useAuthStore } from './stores/auth'
import { useUiStore } from './stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const route = useRoute()
const router = useRouter()

const isOps = computed(() => route.path.startsWith('/ops'))
const canOperate = computed(() => auth.user?.roles.includes('CINEMA_ADMIN') ?? false)
const opsTabs = [
  { key: 'overview', label: '经营概览' },
  { key: 'screenings', label: '场次排片' },
  { key: 'orders', label: '订单管理' },
  { key: 'checkin', label: '取票核销' },
  { key: 'campaigns', label: '营销活动' },
]
const opsTabIcons = [CalendarDays, Clapperboard, Ticket, Search, PanelLeftClose]
const activeOpsTab = computed({
  get: () => (typeof route.query.tab === 'string' ? route.query.tab : 'overview'),
  set: (tab: string) => router.push({ path: '/ops', query: { tab } }),
})

onMounted(() => {
  if (auth.token) auth.fetchMe()
})

function logout() {
  auth.logout()
  ui.toast('已退出登录', 'neutral')
  if (isOps.value) router.push('/')
}
</script>

<template>
  <div v-if="isOps" class="ops-shell">
    <aside class="ops-sidebar">
      <RouterLink to="/" class="ops-brand">
        <span class="ops-brand-mark"><Ticket :size="19" /></span>
        <div>
          <strong>幕间</strong>
          <span>影院运营中心</span>
        </div>
      </RouterLink>

      <nav class="ops-nav" aria-label="运营端导航">
        <span class="ops-nav-label">工作台</span>
        <button
          v-for="tab in opsTabs"
          :key="tab.key"
          :class="{ active: activeOpsTab === tab.key }"
          @click="activeOpsTab = tab.key"
        >
          <component :is="opsTabIcons[opsTabs.indexOf(tab)]" :size="18" />
          {{ tab.label }}
        </button>
      </nav>

      <div class="ops-sidebar-foot">
        <RouterLink to="/" class="ops-back-link">
          <PanelLeftClose :size="16" />
          返回用户端
        </RouterLink>
        <button v-if="auth.isLoggedIn" class="ops-logout" @click="logout">
          <LogOut :size="16" />
          退出登录
        </button>
      </div>
    </aside>

    <div class="ops-main">
      <header class="ops-topbar">
        <div class="ops-context">
          <span>运营中心</span>
          <ChevronDown :size="14" />
          <strong>{{ activeOpsTab === 'overview' ? '经营概览' : opsTabs.find((tab) => tab.key === activeOpsTab)?.label }}</strong>
        </div>
        <div class="ops-account">
          <MapPin :size="15" />
          <span>{{ auth.user?.nickname || '未登录' }}</span>
          <span class="ops-avatar">{{ auth.user?.nickname?.slice(0, 1) || '运' }}</span>
        </div>
      </header>
      <main class="ops-content">
        <RouterView />
      </main>
    </div>
    <nav class="ops-mobile-tabs" aria-label="运营端手机导航">
      <button
        v-for="tab in opsTabs"
        :key="tab.key"
        :class="{ active: activeOpsTab === tab.key }"
        @click="activeOpsTab = tab.key"
      >
        <component :is="opsTabIcons[opsTabs.indexOf(tab)]" :size="17" />
        <span>{{ tab.label }}</span>
      </button>
    </nav>
    <LoginModal />
    <ToastStack />
  </div>

  <div v-else class="mini-shell">
    <header class="mini-header">
      <RouterLink to="/" class="mini-brand">
        <span class="mini-brand-mark"><Ticket :size="18" /></span>
        <strong>幕间</strong>
      </RouterLink>
      <div class="mini-header-actions">
        <button class="mini-location"><MapPin :size="14" /> 上海 <ChevronDown :size="12" /></button>
        <button v-if="!auth.isLoggedIn" class="mini-login" @click="ui.openLogin()">
          <UserRound :size="15" /> 登录
        </button>
        <RouterLink v-else to="/account" class="mini-avatar">
          {{ auth.user?.nickname.slice(0, 1) }}
        </RouterLink>
      </div>
    </header>

    <main class="mini-main">
      <RouterView />
    </main>

    <RouterLink v-if="canOperate" to="/ops" class="ops-entry">
      <Clapperboard :size="16" />
      运营工作台
    </RouterLink>
    <BottomNav v-if="!route.path.startsWith('/booking/')" />
    <LoginModal />
    <ToastStack />
  </div>
</template>
