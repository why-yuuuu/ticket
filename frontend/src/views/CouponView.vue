<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { BadgePercent, ChevronRight, Gift, MapPin, TicketPercent } from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, CouponOffer, MyCoupon } from '../api/types'
import { money, shortDate } from '../lib/format'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'
import { useLocationStore } from '../stores/location'

const auth = useAuthStore()
const ui = useUiStore()
const location = useLocationStore()
const offers = ref<CouponOffer[]>([])
const coupons = ref<MyCoupon[]>([])
const cinemas = ref<Cinema[]>([])
const selectedCinema = ref<number | 'all'>('all')
const loading = ref(true)
const claiming = ref(0)
const error = ref('')

const filteredOffers = computed(() =>
  selectedCinema.value === 'all'
    ? offers.value
    : offers.value.filter((offer) => offer.cinemaId === selectedCinema.value),
)
const availableCount = computed(
  () => coupons.value.filter((coupon) => coupon.status === 'AVAILABLE').length,
)

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [offerList, cinemaList, couponList] = await Promise.all([
      api.couponOffers(undefined, location.selection.cityCode),
      api.cinemas(location.selection.cityCode),
      auth.isLoggedIn ? api.myCoupons() : Promise.resolve([]),
    ])
    offers.value = offerList
    cinemas.value = cinemaList
    coupons.value = couponList
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function claim(offer: CouponOffer) {
  if (!auth.isLoggedIn) {
    ui.openLogin()
    return
  }
  claiming.value = offer.id
  try {
    await api.claimCoupon(offer.id)
    ui.toast('优惠券已放入个人卡包', 'success')
    await load()
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    claiming.value = 0
  }
}

onMounted(load)
watch(() => location.selection.cityCode, () => {
  selectedCinema.value = 'all'
  void load()
})
</script>

<template>
  <div class="coupon-view page">
    <header class="coupon-page-hero">
      <div>
        <span class="section-kicker">TICKET PERKS</span>
        <h1>先领券，再看电影</h1>
        <p>影院限定优惠，领取后可在个人卡包查看。</p>
      </div>
      <RouterLink to="/account?tab=coupons" class="coupon-wallet-link">
        <TicketPercent :size="17" />
        <span>我的卡包{{ availableCount ? ` · ${availableCount} 张可用` : '' }}</span>
        <ChevronRight :size="15" />
      </RouterLink>
    </header>

    <div class="coupon-page-filter" role="group" aria-label="优惠影院筛选">
      <button :class="{ active: selectedCinema === 'all' }" @click="selectedCinema = 'all'">
        全部影院
      </button>
      <button
        v-for="cinema in cinemas"
        :key="cinema.id"
        :class="{ active: selectedCinema === cinema.id }"
        @click="selectedCinema = cinema.id"
      >
        {{ cinema.name.replace('幕间影城 · ', '') }}
      </button>
    </div>

    <div v-if="error" class="error-banner">{{ error }}</div>
    <div v-if="loading" class="coupon-page-loading">
      <div v-for="n in 4" :key="n" class="list-skeleton"></div>
    </div>
    <div v-else-if="!filteredOffers.length" class="coupon-page-empty">
      <Gift :size="32" />
      <strong>当前影院暂无优惠</strong>
      <span>运营发布新活动后会出现在这里。</span>
    </div>
    <div v-else class="coupon-page-grid">
      <article v-for="offer in filteredOffers" :key="offer.id" class="coupon-ticket">
        <div class="coupon-ticket-value">
          <span>¥</span>
          <strong>{{ (offer.discountAmount / 100).toFixed(0) }}</strong>
          <small>立减</small>
        </div>
        <div class="coupon-ticket-info">
          <span class="coupon-ticket-kicker">CINEMA PERK</span>
          <h2>{{ offer.name }}</h2>
          <p><MapPin :size="12" /> {{ offer.cinemaName.replace('幕间影城 · ', '') }}</p>
          <span>满 {{ money(offer.minSpend) }} 可用 · 剩余 {{ offer.remainingStock }} 张</span>
        </div>
        <button
          class="coupon-claim-btn"
          :disabled="claiming === offer.id || offer.remainingStock <= 0"
          @click="claim(offer)"
        >
          {{ claiming === offer.id ? '领取中' : offer.remainingStock <= 0 ? '已抢完' : '立即领取' }}
        </button>
        <span class="coupon-ends">{{ shortDate(offer.endsAt) }} 到期</span>
      </article>
    </div>

    <section class="coupon-note">
      <BadgePercent :size="18" />
      <div>
        <strong>领券后使用</strong>
        <span>待支付页会自动读取本影院可用优惠，一单限用一张。</span>
      </div>
    </section>
  </div>
</template>
