<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import {
  BarChart3,
  ChevronRight,
  Clapperboard,
  ChevronDown,
  ChevronLeft,
  Film,
  LayoutDashboard,
  LogOut,
  MapPin,
  ReceiptText,
  ScanLine,
  Sofa,
  MessageSquareText,
  TicketPercent,
  Ticket,
  UserCog,
  UserRound,
  WalletCards,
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
const accountMenuOpen = ref(false)
const accountModalOpen = ref(false)
const accountMenu = ref<HTMLElement | null>(null)

const isOps = computed(() => route.path.startsWith('/ops'))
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
  document.addEventListener('pointerdown', closeAccountMenu)
})

function closeAccountMenu(event?: PointerEvent) {
  if (event && accountMenu.value?.contains(event.target as Node)) return
  accountMenuOpen.value = false
}

function toggleAccountMenu() {
  accountMenuOpen.value = !accountMenuOpen.value
}

function goTo(path: string) {
  accountMenuOpen.value = false
  router.push(path)
}

onBeforeUnmount(() => {
  document.removeEventListener('pointerdown', closeAccountMenu)
})

function logout() {
  accountMenuOpen.value = false
  auth.logout()
  ui.toast('已退出登录', 'neutral')
  router.push('/')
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
        <div ref="accountMenu" class="ops-account-wrap">
          <button
            class="ops-account"
            aria-label="打开运营账号菜单"
            :aria-expanded="accountMenuOpen"
            @click.stop="toggleAccountMenu"
          >
            <MapPin :size="15" />
            <span class="ops-account-name">{{ auth.user?.nickname || '未登录' }}</span>
            <span class="ops-avatar">{{ auth.user?.nickname?.slice(0, 1) || '运' }}</span>
            <ChevronDown :size="12" />
          </button>
          <div v-if="accountMenuOpen" class="account-popover ops-account-popover">
            <div class="account-popover-head">
              <span>{{ auth.user?.nickname }}</span>
              <small>{{ auth.user?.phone }}</small>
            </div>
            <button @click="goTo('/ops')">
              <LayoutDashboard :size="15" />
              经营概览
              <ChevronRight :size="13" />
            </button>
            <button @click="accountMenuOpen = false; accountModalOpen = true">
              <UserCog :size="15" />
              账号信息
              <ChevronRight :size="13" />
            </button>
            <button class="danger" @click="logout">
              <LogOut :size="15" />
              退出登录
            </button>
          </div>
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
        {{ route.path.startsWith('/booking') ? '选择座位' : route.path.startsWith('/pay/') ? '确认支付' : route.path.startsWith('/account') ? '我的' : '影片详情' }}
      </strong>
      <div class="mini-header-actions">
        <button v-if="!auth.isLoggedIn" class="mini-login" @click="ui.openLogin()">
          <UserRound :size="15" /> 登录
        </button>
        <div v-else ref="accountMenu" class="mini-account-wrap">
          <button
            class="mini-avatar"
            aria-label="打开账号菜单"
            :aria-expanded="accountMenuOpen"
            @click.stop="toggleAccountMenu"
          >
            {{ auth.user?.nickname.slice(0, 1) }}
          </button>
          <div v-if="accountMenuOpen" class="account-popover">
            <div class="account-popover-head">
              <span>{{ auth.user?.nickname }}</span>
              <small>{{ auth.user?.phone }}</small>
            </div>
            <template v-if="!auth.user?.roles.includes('CINEMA_ADMIN')">
              <button @click="goTo('/account')">
                <UserRound :size="15" />
                个人主页
                <ChevronRight :size="13" />
              </button>
              <button @click="goTo('/account?tab=coupons')">
                <WalletCards :size="15" />
                我的卡包
                <ChevronRight :size="13" />
              </button>
            </template>
            <button @click="accountMenuOpen = false; accountModalOpen = true">
              <UserCog :size="15" />
              账号信息
              <ChevronRight :size="13" />
            </button>
            <button class="danger" @click="logout">
              <LogOut :size="15" />
              退出登录
            </button>
          </div>
        </div>
      </div>
    </header>

    <main class="mini-main">
      <RouterView />
    </main>

    <BottomNav v-if="!route.path.startsWith('/booking/') && !route.path.startsWith('/pay/')" />
    <LoginModal />
    <ToastStack />
  </div>

  <div v-if="accountModalOpen" class="modal-backdrop" @click.self="accountModalOpen = false">
    <section class="account-info-modal" role="dialog" aria-modal="true" aria-labelledby="account-info-title">
      <button class="modal-close icon-btn" aria-label="关闭" @click="accountModalOpen = false">
        <ChevronLeft :size="18" />
      </button>
      <span class="section-kicker">ACCOUNT</span>
      <h2 id="account-info-title">账号信息</h2>
      <dl>
        <dt>昵称</dt>
        <dd>{{ auth.user?.nickname }}</dd>
        <dt>手机号</dt>
        <dd>{{ auth.user?.phone }}</dd>
        <dt>账号角色</dt>
        <dd>{{ auth.user?.roles.includes('CINEMA_ADMIN') ? '影院运营' : '观众' }}</dd>
      </dl>
      <button class="btn btn-primary btn-block" @click="accountModalOpen = false">完成</button>
    </section>
  </div>
</template>
