<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { Home, MapPin, TicketPercent, UserRound } from 'lucide-vue-next'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const auth = useAuthStore()
const items = computed(() => [
  { to: '/', label: '首页', icon: Home, active: route.path === '/' || route.path.startsWith('/movies/') },
  { to: '/cinemas', label: '影院', icon: MapPin, active: route.path === '/cinemas' },
  { to: '/coupons', label: '优惠券', icon: TicketPercent, active: route.path === '/coupons' },
  { to: '/account', label: '我的', icon: UserRound, active: route.path === '/account' },
])
</script>

<template>
  <nav class="bottom-nav" aria-label="移动端主导航">
    <RouterLink
      v-for="item in items"
      :key="item.to"
      :to="item.to"
      :class="{ active: item.active }"
    >
      <component :is="item.icon" :size="21" :stroke-width="item.active ? 2.3 : 1.8" />
      <span>{{ item.label }}</span>
      <i v-if="item.to === '/account' && auth.isLoggedIn"></i>
    </RouterLink>
  </nav>
</template>
