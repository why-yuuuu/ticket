<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  BarChart3,
  Clapperboard,
  ChevronDown,
  ChevronLeft,
  Film,
  LayoutDashboard,
  LogOut,
  MapPin,
  PanelLeftClose,
  ReceiptText,
  ScanLine,
  Sofa,
  MessageSquareText,
  TicketPercent,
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
  { key: 'overview', label: '经营概览', icon: LayoutDashboard, group: '工作台' },
  { key: 'screenings', label: '场次排片', icon: Clapperboard, group: '影院' },
  { key: 'movies', label: '影片管理', icon: Film, group: '影院' },
  { key: 'halls', label: '影厅座位', icon: Sofa, group: '影院' },
  { key: 'orders', label: '订单管理', icon: ReceiptText, group: '交易' },
  { key: 'checkin', label: '取票核销', icon: ScanLine, group: '交易' },
  { key: 'campaigns', label: '营销活动', icon: TicketPercent, group: '增长' },
  { key: 'reviews', label: '评论管理', icon: MessageSquareText, group: '增长' },
  { key: 'analytics', label: '经营分析', icon: BarChart3, group: '增长' },
]
const opsMobileTabs = [
  { key: 'overview', label: '概览', icon: LayoutDashboard },
  { key: 'cinema', label: '影院', icon: Clapperboard, defaultTab: 'screenings' },
  { key: 'trade', label: '交易', icon: ReceiptText, defaultTab: 'orders' },
  { key: 'growth', label: '增长', icon: BarChart3, defaultTab: 'campaigns' },
]
const activeMobileGroup = computed(() => {
  const tab = opsTabs.find((item) => item.key === activeOpsTab.value)
  if (!tab || tab.key === 'overview') return 'overview'
  if (['screenings', 'movies', 'halls'].includes(tab.key)) return 'cinema'
  if (['orders', 'checkin'].includes(tab.key)) return 'trade'
  return 'growth'
})
const mobileContextRow = computed(() =>
  ['screenings', 'movies', 'halls'].includes(activeOpsTab.value)
    ? ['screenings', 'movies', 'halls']
    : ['orders', 'checkin'].includes(activeOpsTab.value)
      ? ['orders', 'checkin']
      : ['campaigns', 'reviews', 'analytics'],
)
const mobileContextTabs = computed(() =>
  opsTabs.filter((tab) => mobileContextRow.value.includes(tab.key)),
)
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
        <template v-for="group in ['工作台', '影院', '交易', '增长']" :key="group">
          <span class="ops-nav-label">{{ group }}</span>
          <button
            v-for="tab in opsTabs.filter((item) => item.group === group)"
            :key="tab.key"
            :class="{ active: activeOpsTab === tab.key }"
            @click="activeOpsTab = tab.key"
          >
            <component :is="tab.icon" :size="18" />
            {{ tab.label }}
          </button>
        </template>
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
      <nav class="ops-mobile-context" aria-label="运营端功能区">
        <button
          v-for="tab in mobileContextTabs"
          :key="tab.key"
          :class="{ active: activeOpsTab === tab.key }"
          @click="activeOpsTab = tab.key"
        >
          {{ tab.label }}
        </button>
      </nav>
      <main class="ops-content">
        <RouterView />
      </main>
    </div>
    <nav class="ops-mobile-tabs" aria-label="运营端手机导航">
      <button
        v-for="tab in opsMobileTabs"
        :key="tab.key"
        :class="{ active: activeMobileGroup === tab.key }"
        @click="activeOpsTab = tab.defaultTab || tab.key"
      >
        <component :is="tab.icon" :size="19" />
        <span>{{ tab.label }}</span>
      </button>
    </nav>
    <LoginModal />
    <ToastStack />
  </div>

  <div v-else class="mini-shell">
    <header class="mini-header" :class="{ 'is-subpage': route.meta.top }">
      <button v-if="route.meta.top" class="mini-back" aria-label="返回" @click="router.back()">
        <ChevronLeft :size="22" />
      </button>
      <RouterLink v-else to="/" class="mini-brand">
        <span class="mini-brand-mark"><Ticket :size="18" /></span>
        <strong>幕间</strong>
      </RouterLink>
      <strong v-if="route.meta.top" class="mini-subpage-title">
        {{ route.path.startsWith('/booking') ? '选择座位' : route.path.startsWith('/account') ? '我的' : route.path.startsWith('/reviews') ? '影评' : '影片详情' }}
      </strong>
      <div class="mini-header-actions">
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

    <RouterLink v-if="canOperate && route.path === '/account'" to="/ops" class="ops-entry">
      <Clapperboard :size="16" />
      运营工作台
    </RouterLink>
    <BottomNav v-if="!route.path.startsWith('/booking/')" />
    <LoginModal />
    <ToastStack />
  </div>
</template>
