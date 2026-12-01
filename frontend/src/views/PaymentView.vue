<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  BadgePercent,
  Check,
  Clock3,
  CreditCard,
  LoaderCircle,
  MapPin,
  ShieldCheck,
  TicketCheck,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, Movie, MyCoupon, Order, Screening } from '../api/types'
import { fullDateTime, money, orderStatusText } from '../lib/format'
import { useUiStore } from '../stores/ui'

const route = useRoute()
const router = useRouter()
const ui = useUiStore()

const order = ref<Order | null>(null)
const screening = ref<Screening | null>(null)
const movie = ref<Movie | null>(null)
const cinema = ref<Cinema | null>(null)
const coupons = ref<MyCoupon[]>([])
const selectedCouponId = ref<number | null>(null)
const loading = ref(true)
const applyingCoupon = ref(false)
const paying = ref(false)
const cancelling = ref(false)
const error = ref('')
const now = ref(Date.now())
const tickets = ref<{ ticketNo: string; pickupCode: string }[]>([])
let clock: number | undefined

const usableCoupons = computed(() =>
  coupons.value.filter(
    (coupon) =>
      (coupon.status === 'AVAILABLE'
        || (coupon.status === 'LOCKED' && coupon.claimId === order.value?.couponClaimId))
      && coupon.cinemaId === screening.value?.cinemaId
      && Boolean(order.value)
      && order.value!.originalAmount >= coupon.minSpend,
  ),
)
const remaining = computed(() => {
  if (!order.value) return 0
  return Math.max(0, Math.floor((new Date(order.value.expiresAt).getTime() - now.value) / 1000))
})
const countdown = computed(() => {
  const minutes = Math.floor(remaining.value / 60)
  const seconds = remaining.value % 60
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
})
const expired = computed(() => Boolean(order.value) && remaining.value <= 0)
const paid = computed(() => tickets.value.length > 0)
const pending = computed(() => order.value?.status === 'PENDING_PAYMENT')
const stateTitle = computed(() => {
  if (!order.value) return ''
  if (order.value.status === 'TICKET_ISSUED') return '票券已出票'
  if (order.value.status === 'USED') return '票券已核销'
  if (order.value.status === 'REFUNDED') return '订单已退款'
  if (order.value.status === 'CLOSED') return '订单已关闭'
  return orderStatusText[order.value.status] ?? order.value.status
})
const stateMessage = computed(() => {
  if (!order.value) return ''
  if (order.value.status === 'TICKET_ISSUED') {
    return '订单已经支付并出票，请前往票夹查看取票码。'
  }
  if (order.value.status === 'USED') {
    return '票券已经核销，订单不能再支付或退款。'
  }
  if (order.value.status === 'REFUNDED') {
    return '退款已完成，票券已作废，座位已经重新开放。'
  }
  if (order.value.status === 'CLOSED') {
    return '订单已经关闭，座位和优惠券已经释放。'
  }
  return '订单状态已更新，请返回订单列表查看。'
})

async function load() {
  loading.value = true
  error.value = ''
  try {
    const detail = await api.order(String(route.params.orderNo))
    order.value = detail
    selectedCouponId.value = detail.couponClaimId ?? null
    const [screeningDetail, cinemaList] = await Promise.all([
      api.screening(detail.screeningId),
      api.cinemas(),
    ])
    screening.value = screeningDetail
    cinema.value = cinemaList.find((item) => item.id === screeningDetail.cinemaId) ?? null
    movie.value = await api.movie(screeningDetail.movieId)
    if (detail.status === 'PENDING_PAYMENT') {
      coupons.value = await api.myCoupons()
    }
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function chooseCoupon(couponId: number | null) {
  if (!order.value || applyingCoupon.value || order.value.status !== 'PENDING_PAYMENT') return
  if (couponId === (order.value.couponClaimId ?? null)) return
  applyingCoupon.value = true
  error.value = ''
  try {
    order.value = await api.updateOrderCoupon(order.value.orderNo, couponId)
    selectedCouponId.value = order.value.couponClaimId ?? null
    coupons.value = await api.myCoupons().catch(() => coupons.value)
    ui.toast(couponId ? '优惠券已应用' : '已取消使用优惠券', 'success')
  } catch (err) {
    error.value = apiError(err)
  } finally {
    applyingCoupon.value = false
  }
}

async function pay() {
  if (!order.value) return
  paying.value = true
  error.value = ''
  try {
    const result = await api.pay(order.value.orderNo)
    tickets.value = result.tickets ?? []
    ui.toast('支付成功，票券已放入票夹', 'success')
  } catch (err) {
    error.value = apiError(err)
  } finally {
    paying.value = false
  }
}

async function cancel() {
  if (!order.value) return
  cancelling.value = true
  error.value = ''
  try {
    await api.cancelOrder(order.value.orderNo)
    ui.toast('订单已取消，座位和优惠券已释放')
    await router.push('/account?tab=orders')
  } catch (err) {
    error.value = apiError(err)
    await load().catch(() => undefined)
  } finally {
    cancelling.value = false
  }
}

onMounted(async () => {
  await load()
  clock = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (clock) window.clearInterval(clock)
})
</script>

<template>
  <div class="payment-view page page-top">
    <header class="payment-head">
      <button class="btn btn-ghost btn-sm" @click="router.back()">
        <ArrowLeft :size="16" />
        返回
      </button>
      <div>
        <span class="section-kicker">CHECKOUT</span>
        <h1>{{ paid ? '出票完成' : pending ? '确认支付' : stateTitle }}</h1>
      </div>
      <div v-if="order && pending" class="payment-countdown" :class="{ expired }">
        <Clock3 :size="15" />
        <strong>{{ expired ? '已过期' : countdown }}</strong>
      </div>
    </header>

    <div v-if="loading" class="payment-loading">
      <div class="list-skeleton"></div>
    </div>
    <div v-else-if="error && !order" class="empty-panel">
      <p>{{ error }}</p>
      <RouterLink to="/account?tab=orders" class="btn btn-primary btn-sm">返回我的订单</RouterLink>
    </div>
    <div v-else-if="order" class="payment-layout">
      <section class="payment-main">
        <div v-if="paid" class="payment-success">
          <span class="success-icon"><Check :size="30" /></span>
          <span class="section-kicker">TICKETS ISSUED</span>
          <h2>好位置，已经留给你了</h2>
          <p>{{ tickets.length }} 张票券已出票，取票码可在「我的票夹」查看。</p>
          <div class="issued-codes">
            <span v-for="ticket in tickets" :key="ticket.ticketNo">{{ ticket.pickupCode }}</span>
          </div>
          <div class="success-actions">
            <RouterLink to="/account?tab=tickets" class="btn btn-primary">
              <TicketCheck :size="17" />
              查看我的票券
            </RouterLink>
            <RouterLink to="/" class="btn btn-outline">继续选片</RouterLink>
          </div>
        </div>
        <template v-else-if="pending">
          <section class="payment-card payment-film">
            <img v-if="movie?.posterUrl" :src="movie.posterUrl" :alt="movie.title" />
            <div>
              <span class="section-kicker">YOUR SCREENING</span>
              <h2>{{ movie?.title }}</h2>
              <p><MapPin :size="14" /> {{ cinema?.name }}</p>
              <p><Clock3 :size="14" /> {{ screening ? fullDateTime(screening.startsAt) : '' }}</p>
              <span>{{ screening?.format }} · {{ screening?.language }}</span>
            </div>
          </section>

          <section class="payment-card">
            <div class="payment-card-head">
              <div><h2>座位与取票信息</h2><span>{{ order.items.length }} 张票</span></div>
              <span class="payment-order-no">{{ order.orderNo }}</span>
            </div>
            <div class="selected-seats payment-seats">
              <span v-for="item in order.items" :key="item.seatLabel">{{ item.seatLabel }}</span>
            </div>
            <p class="payment-contact">取票联系人 {{ order.contactName }} · {{ order.contactPhone }}</p>
          </section>

          <section class="payment-card payment-coupons">
            <div class="payment-card-head">
              <div><h2>优惠券</h2><span>一单限用一张</span></div>
              <BadgePercent :size="18" />
            </div>
            <p v-if="!usableCoupons.length" class="payment-empty">
              本影院暂无满足门槛的可用优惠券。
            </p>
            <div v-else class="payment-coupon-list">
              <button
                v-for="coupon in usableCoupons"
                :key="coupon.claimId"
                class="coupon-option"
                :class="{ active: selectedCouponId === coupon.claimId }"
                :disabled="applyingCoupon"
                @click="chooseCoupon(coupon.claimId)"
              >
                <span class="coupon-option-value">{{ money(coupon.discountAmount) }}</span>
                <span>
                  <strong>{{ coupon.name }}</strong>
                  <small>满 {{ money(coupon.minSpend) }} 可用</small>
                </span>
                <Check v-if="selectedCouponId === coupon.claimId" :size="15" />
              </button>
            </div>
            <button
              v-if="selectedCouponId"
              class="coupon-clear"
              :disabled="applyingCoupon"
              @click="chooseCoupon(null)"
            >
              不使用优惠券
            </button>
          </section>
        </template>
        <section v-else class="payment-state-card">
          <span class="section-kicker">ORDER STATUS</span>
          <h2>{{ stateTitle }}</h2>
          <p>{{ stateMessage }}</p>
          <div class="payment-state-meta">
            <span>订单号 {{ order.orderNo }}</span>
            <span>{{ order.items.length }} 张票 · {{ money(order.totalAmount) }}</span>
          </div>
          <div class="success-actions">
            <RouterLink
              :to="order.status === 'TICKET_ISSUED' || order.status === 'USED'
                ? '/account?tab=tickets'
                : '/account?tab=orders'"
              class="btn btn-primary"
            >
              <TicketCheck :size="17" />
              {{ order.status === 'TICKET_ISSUED' || order.status === 'USED' ? '查看我的票券' : '查看我的订单' }}
            </RouterLink>
            <RouterLink to="/" class="btn btn-outline">继续选片</RouterLink>
          </div>
        </section>
      </section>

      <aside v-if="pending && !paid" class="payment-card payment-summary">
        <h2>支付明细</h2>
        <div class="payment-line"><span>票面金额</span><strong>{{ money(order.originalAmount) }}</strong></div>
        <div class="payment-line discount">
          <span>优惠</span>
          <strong>-{{ money(order.discountAmount) }}</strong>
        </div>
        <div class="payment-total">
          <span>实付</span>
          <strong>{{ money(order.totalAmount) }}</strong>
        </div>
        <p v-if="error" class="form-error">{{ error }}</p>
        <button
          class="btn btn-primary btn-block btn-lg"
          :disabled="paying || expired || applyingCoupon"
          @click="pay"
        >
          <LoaderCircle v-if="paying" class="spin" :size="18" />
          <CreditCard v-else :size="18" />
          {{ paying ? '正在支付' : expired ? '订单已过期' : `模拟支付 ${money(order.totalAmount)}` }}
        </button>
        <button class="payment-cancel" :disabled="cancelling" @click="cancel">
          {{ cancelling ? '正在取消' : expired ? '取消已过期订单' : '取消订单并释放座位' }}
        </button>
        <div class="summary-trust">
          <span><ShieldCheck :size="14" /> 金额由服务端计算</span>
          <span><Clock3 :size="14" /> 座位和订单保留 10 分钟</span>
        </div>
      </aside>
    </div>
  </div>
</template>
