<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  Check,
  Clock3,
  CreditCard,
  Film,
  LoaderCircle,
  MapPin,
  Percent,
  ShieldCheck,
  TicketCheck,
  UserRound,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type {
  Cinema,
  HoldResult,
  Movie,
  MyCoupon,
  Order,
  Screening,
  Seat,
} from '../api/types'
import { fullDateTime, money } from '../lib/format'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const ui = useUiStore()

const screening = ref<Screening | null>(null)
const movie = ref<Movie | null>(null)
const cinema = ref<Cinema | null>(null)
const seats = ref<Seat[]>([])
const selectedSeatIds = ref<number[]>([])
const hold = ref<HoldResult | null>(null)
const order = ref<Order | null>(null)
const loading = ref(true)
const holding = ref(false)
const ordering = ref(false)
const paying = ref(false)
const error = ref('')
const successTickets = ref(0)
const issuedTickets = ref<{ ticketNo: string; pickupCode: string }[]>([])
const coupons = ref<MyCoupon[]>([])
const selectedCouponId = ref<number | null>(null)
const now = ref(Date.now())
let clock: number | undefined

const form = reactive({
  contactName: auth.user?.nickname ?? '',
  contactPhone: auth.user?.phone ?? '',
})

const step = computed(() => {
  if (successTickets.value) return 4
  if (order.value) return 3
  if (hold.value) return 2
  return 1
})

const selectedSeats = computed(() =>
  seats.value.filter((seat) => selectedSeatIds.value.includes(seat.id)),
)
const selectedTotal = computed(() =>
  selectedSeats.value.reduce((sum, seat) => sum + seat.price, 0),
)
const originalTotal = computed(() => hold.value?.totalAmount ?? selectedTotal.value)
const selectedCoupon = computed(
  () => coupons.value.find((coupon) => coupon.claimId === selectedCouponId.value) ?? null,
)
const payableTotal = computed(() =>
  Math.max(0, originalTotal.value - (selectedCoupon.value?.discountAmount ?? 0)),
)
const rows = computed(() => {
  const result: { row: number; seats: Seat[] }[] = []
  for (const seat of seats.value) {
    let row = result.find((item) => item.row === seat.row)
    if (!row) {
      row = { row: seat.row, seats: [] }
      result.push(row)
    }
    row.seats.push(seat)
  }
  return result.sort((a, b) => a.row - b.row)
})
const maxColumn = computed(() => Math.max(0, ...seats.value.map((seat) => seat.column)))
const soldCount = computed(() => seats.value.filter((seat) => seat.status === 'SOLD').length)
const holdRemaining = computed(() => {
  if (!hold.value) return 0
  return Math.max(0, Math.floor((new Date(hold.value.expiresAt).getTime() - now.value) / 1000))
})
const holdExpired = computed(() => Boolean(hold.value) && holdRemaining.value <= 0)
const holdClock = computed(() => {
  const minutes = Math.floor(holdRemaining.value / 60)
  const seconds = holdRemaining.value % 60
  return `${String(minutes).padStart(2, '0')}:${String(seconds).padStart(2, '0')}`
})

function seatClass(seat: Seat) {
  return {
    sold: seat.status === 'SOLD',
    held: seat.status === 'HELD',
    disabled: seat.status === 'DISABLED',
    selected: selectedSeatIds.value.includes(seat.id),
  }
}

function toggleSeat(seat: Seat) {
  if (seat.status !== 'AVAILABLE' || hold.value) return
  if (selectedSeatIds.value.includes(seat.id)) {
    selectedSeatIds.value = selectedSeatIds.value.filter((id) => id !== seat.id)
    return
  }
  if (selectedSeatIds.value.length >= 8) {
    ui.toast('单笔最多选择 8 个座位', 'error')
    return
  }
  selectedSeatIds.value = [...selectedSeatIds.value, seat.id]
}

async function refreshSeats() {
  const data = await api.seats(String(route.params.screeningId))
  seats.value = data.seats
  selectedSeatIds.value = selectedSeatIds.value.filter((id) =>
    data.seats.some((seat) => seat.id === id && seat.status === 'AVAILABLE'),
  )
}

async function lockSeats() {
  error.value = ''
  if (!auth.isLoggedIn) {
    ui.openLogin()
    return
  }
  if (!selectedSeatIds.value.length) {
    ui.toast('请先选择座位', 'error')
    return
  }
  holding.value = true
  try {
    hold.value = await api.holdSeats(
      Number(route.params.screeningId),
      selectedSeatIds.value,
    )
    form.contactName = form.contactName || auth.user?.nickname || ''
    form.contactPhone = form.contactPhone || auth.user?.phone || ''
    if (screening.value) {
      coupons.value = await api.availableCoupons(screening.value.cinemaId)
      selectedCouponId.value = null
    }
    await refreshSeats()
    ui.toast('座位已为你保留 10 分钟', 'success')
  } catch (err) {
    error.value = apiError(err)
    await refreshSeats().catch(() => undefined)
  } finally {
    holding.value = false
  }
}

async function submitOrder() {
  if (!hold.value) return
  if (!form.contactName.trim() || !/^1\d{10}$/.test(form.contactPhone)) {
    error.value = '请填写联系人和 11 位手机号'
    return
  }
  ordering.value = true
  error.value = ''
  try {
    order.value = await api.createOrder({
      holdToken: hold.value.holdToken,
      contactName: form.contactName.trim(),
      contactPhone: form.contactPhone,
      idempotencyKey: crypto.randomUUID(),
      couponClaimId: selectedCouponId.value ?? undefined,
    })
    await refreshSeats()
    ui.toast('订单已创建，请完成支付', 'success')
  } catch (err) {
    error.value = apiError(err)
  } finally {
    ordering.value = false
  }
}

async function payOrder() {
  if (!order.value) return
  paying.value = true
  error.value = ''
  try {
    const payment = await api.pay(order.value.orderNo)
    issuedTickets.value = payment.tickets ?? []
    successTickets.value = payment.tickets.length
    await refreshSeats()
    ui.toast('支付成功，票券已放入票夹', 'success')
  } catch (err) {
    error.value = apiError(err)
  } finally {
    paying.value = false
  }
}

onMounted(async () => {
  try {
    const initial = await api.screening(String(route.params.screeningId))
    screening.value = initial
    const [movieDetail, cinemaList, seatMap] = await Promise.all([
      api.movie(initial.movieId),
      api.cinemas(),
      api.seats(String(route.params.screeningId)),
    ])
    movie.value = movieDetail
    cinema.value = cinemaList.find((item) => item.id === initial.cinemaId) ?? null
    seats.value = seatMap.seats
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
  clock = window.setInterval(() => {
    now.value = Date.now()
  }, 1000)
})

onBeforeUnmount(() => {
  if (clock) window.clearInterval(clock)
})
</script>

<template>
  <div class="booking-view">
    <div v-if="loading" class="page booking-loading">
      <div class="seat-skeleton"></div>
    </div>
    <div v-else-if="error && !screening" class="page error-state">
      <p>{{ error }}</p>
      <RouterLink to="/" class="btn btn-primary">返回热映</RouterLink>
    </div>
    <template v-else-if="screening && movie">
      <header class="booking-head page">
        <button class="btn btn-ghost btn-sm back-button" @click="router.back()">
          <ArrowLeft :size="16" />
          返回
        </button>
        <div class="booking-title">
          <div>
            <span class="section-kicker">SELECT YOUR SEATS</span>
            <h1>{{ movie.title }}</h1>
          </div>
          <div class="booking-facts">
            <span><MapPin :size="15" /> {{ cinema?.name }}</span>
            <span><Clock3 :size="15" /> {{ fullDateTime(screening.startsAt) }}</span>
            <span class="format-pill">{{ screening.format }}</span>
          </div>
        </div>
        <ol class="booking-steps">
          <li :class="{ active: step === 1, done: step > 1 }"><span>1</span>选座</li>
          <li :class="{ active: step === 2, done: step > 2 }"><span>2</span>确认</li>
          <li :class="{ active: step === 3, done: step > 3 }"><span>3</span>支付</li>
          <li :class="{ active: step === 4 }"><span>4</span>出票</li>
        </ol>
      </header>

      <div class="page booking-layout">
        <section class="seat-area">
          <div v-if="!order && !successTickets" class="screen-stage">
            <div class="screen-curve"></div>
            <span>银幕</span>
          </div>

          <div v-if="successTickets" class="booking-success">
            <span class="success-icon"><Check :size="30" /></span>
            <span class="section-kicker">TICKETS ISSUED</span>
            <h2>好位置，已经留给你了</h2>
            <p>支付成功，{{ successTickets }} 张票券已出票。取票码可在「我的票夹」查看。</p>
            <div class="issued-codes">
              <span v-for="ticket in issuedTickets" :key="ticket.ticketNo">
                {{ ticket.pickupCode }}
              </span>
            </div>
            <div class="success-actions">
              <RouterLink to="/account?tab=tickets" class="btn btn-primary">
                <TicketCheck :size="17" />
                查看我的票券
              </RouterLink>
              <RouterLink to="/" class="btn btn-outline">继续选片</RouterLink>
            </div>
          </div>

          <template v-else>
            <div class="seat-legend">
              <span><i class="legend-dot available"></i>可选</span>
              <span><i class="legend-dot selected"></i>已选</span>
              <span><i class="legend-dot held"></i>占用中</span>
              <span><i class="legend-dot sold"></i>已售</span>
            </div>
            <div class="seat-map-wrap">
              <div
                class="seat-map"
                :style="{ '--seat-cols': maxColumn }"
              >
                <div v-for="row in rows" :key="row.row" class="seat-row">
                  <span class="row-label">{{ String.fromCharCode(64 + row.row) }}</span>
                  <button
                    v-for="seat in row.seats"
                    :key="seat.id"
                    class="seat"
                    :class="seatClass(seat)"
                    :style="{ gridColumn: seat.column }"
                    :disabled="seat.status !== 'AVAILABLE' || Boolean(hold)"
                    :title="`${seat.label} · ${money(seat.price)}`"
                    :aria-label="`${seat.label}，${money(seat.price)}，${
                      seat.status === 'AVAILABLE' ? '可选' : '不可选'
                    }`"
                    @click="toggleSeat(seat)"
                  >
                    {{ seat.column }}
                  </button>
                  <span class="row-label">{{ String.fromCharCode(64 + row.row) }}</span>
                </div>
              </div>
            </div>
            <div class="seat-map-foot">
              <span>已售 {{ soldCount }} / {{ seats.length }}</span>
              <span>前后排差价已计入座位价格</span>
            </div>
          </template>
        </section>

        <aside v-if="!successTickets" class="booking-summary">
          <div class="summary-film">
            <img :src="movie.posterUrl" :alt="movie.title" />
            <div>
              <strong>{{ movie.title }}</strong>
              <span>{{ fullDateTime(screening.startsAt) }}</span>
              <span>{{ cinema?.name }}</span>
              <span>{{ screening.format }} · {{ screening.language }}</span>
            </div>
          </div>

          <div class="summary-section">
            <div class="summary-label">
              <span>已选座位</span>
              <span v-if="hold" class="hold-clock">
                <Clock3 :size="13" />
                {{ holdRemaining > 0 ? holdClock : '已失效' }}
              </span>
            </div>
            <div v-if="selectedSeats.length" class="selected-seats">
              <span v-for="seat in selectedSeats" :key="seat.id">{{ seat.label }}</span>
            </div>
            <p v-else class="summary-empty">请在左侧座位图选择座位，最多 8 个</p>
          </div>

          <div v-if="hold && !order" class="summary-section">
            <div class="summary-label"><span>取票联系人</span></div>
            <div class="contact-form">
              <label class="field">
                <span>姓名</span>
                <div class="input-with-icon">
                  <UserRound :size="15" />
                  <input v-model.trim="form.contactName" maxlength="30" placeholder="联系人姓名" />
                </div>
              </label>
              <label class="field">
                <span>手机号</span>
                <input
                  v-model.trim="form.contactPhone"
                  inputmode="tel"
                  maxlength="11"
                  placeholder="11 位手机号"
                />
              </label>
            </div>
          </div>

          <div class="summary-total">
            <span>{{ order ? '实付' : '合计' }}</span>
            <div>
              <del v-if="order?.discountAmount"> {{ money(order.originalAmount) }} </del>
              <strong>{{ money(order?.totalAmount ?? payableTotal) }}</strong>
            </div>
          </div>
          <div v-if="order?.discountAmount" class="summary-discount">
            <Percent :size="13" />
            已优惠 {{ money(order.discountAmount) }}
          </div>

          <div v-if="hold && !order && coupons.length" class="summary-section coupon-picker">
            <div class="summary-label"><span>优惠券</span></div>
            <button
              v-for="coupon in coupons"
              :key="coupon.claimId"
              class="coupon-option"
              :class="{
                active: selectedCouponId === coupon.claimId,
                disabled: originalTotal < coupon.minSpend,
              }"
              :disabled="originalTotal < coupon.minSpend"
              @click="selectedCouponId = coupon.claimId"
            >
              <span class="coupon-option-value">{{ money(coupon.discountAmount) }}</span>
              <span>
                <strong>{{ coupon.name }}</strong>
                <small>满 {{ money(coupon.minSpend) }} 可用</small>
              </span>
              <Check v-if="selectedCouponId === coupon.claimId" :size="15" />
            </button>
            <button
              v-if="selectedCouponId"
              class="coupon-clear"
              @click="selectedCouponId = null"
            >
              不使用优惠券
            </button>
          </div>

          <p v-if="error" class="form-error">{{ error }}</p>

          <button
            v-if="!hold && !order"
            class="btn btn-primary btn-block btn-lg"
            :disabled="!selectedSeats.length || holding"
            @click="lockSeats"
          >
            <LoaderCircle v-if="holding" class="spin" :size="18" />
            <TicketCheck v-else :size="18" />
            {{ holding ? '正在锁定座位' : auth.isLoggedIn ? '确认选座' : '登录并选座' }}
          </button>
          <button
            v-else-if="hold && !order"
            class="btn btn-primary btn-block btn-lg"
            :disabled="ordering || holdRemaining <= 0"
            @click="submitOrder"
          >
            <LoaderCircle v-if="ordering" class="spin" :size="18" />
            <TicketCheck v-else :size="18" />
            {{ ordering ? '正在创建订单' : holdExpired ? '占座已失效' : '提交订单' }}
          </button>
          <button
            v-else-if="order && !successTickets"
            class="btn btn-primary btn-block btn-lg"
            :disabled="paying"
            @click="payOrder"
          >
            <LoaderCircle v-if="paying" class="spin" :size="18" />
            <CreditCard v-else :size="18" />
            {{ paying ? '正在支付' : `模拟支付 ${money(order.totalAmount)}` }}
          </button>

          <div class="summary-trust">
            <span><ShieldCheck :size="14" /> 服务端权威计价</span>
            <span><Film :size="14" /> 一票一座</span>
          </div>
        </aside>
      </div>
    </template>
  </div>
</template>
