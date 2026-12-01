<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  Clock3,
  Film,
  LoaderCircle,
  MapPin,
  ShieldCheck,
  TicketCheck,
  UserRound,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type {
  Cinema,
  Movie,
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
const loading = ref(true)
const holding = ref(false)
const error = ref('')
const form = reactive({
  contactName: auth.user?.nickname ?? '',
  contactPhone: auth.user?.phone ?? '',
})

const selectedSeats = computed(() =>
  seats.value.filter((seat) => selectedSeatIds.value.includes(seat.id)),
)
const selectedTotal = computed(() =>
  selectedSeats.value.reduce((sum, seat) => sum + seat.price, 0),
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
function seatClass(seat: Seat) {
  return {
    sold: seat.status === 'SOLD',
    held: seat.status === 'HELD',
    disabled: seat.status === 'DISABLED',
    selected: selectedSeatIds.value.includes(seat.id),
  }
}

function toggleSeat(seat: Seat) {
  if (seat.status !== 'AVAILABLE') return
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

async function confirmBooking() {
  error.value = ''
  if (!auth.isLoggedIn) {
    ui.openLogin()
    return
  }
  if (!selectedSeatIds.value.length) {
    ui.toast('请先选择座位', 'error')
    return
  }
  form.contactName = auth.user?.nickname ?? ''
  form.contactPhone = auth.user?.phone ?? ''
  holding.value = true
  try {
    const hold = await api.holdSeats(
      Number(route.params.screeningId),
      selectedSeatIds.value,
    )
    const created = await api.createOrder({
      holdToken: hold.holdToken,
      contactName: form.contactName,
      contactPhone: form.contactPhone,
      idempotencyKey: crypto.randomUUID(),
    })
    ui.toast('订单已创建，请在 10 分钟内完成支付', 'success')
    await router.push(`/pay/${created.orderNo}`)
  } catch (err) {
    error.value = apiError(err)
    await refreshSeats().catch(() => undefined)
  } finally {
    holding.value = false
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
          <li class="active"><span>1</span>选座</li>
          <li><span>2</span>待支付</li>
          <li><span>3</span>出票</li>
        </ol>
      </header>

      <div class="page booking-layout">
        <section class="seat-area">
          <div class="screen-stage">
            <div class="screen-curve"></div>
            <span>银幕</span>
          </div>

          <template>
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
                    :disabled="seat.status !== 'AVAILABLE'"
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

        <aside class="booking-summary">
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
            </div>
            <div v-if="selectedSeats.length" class="selected-seats">
              <span v-for="seat in selectedSeats" :key="seat.id">{{ seat.label }}</span>
            </div>
            <p v-else class="summary-empty">请在左侧座位图选择座位，最多 8 个</p>
          </div>

          <div class="summary-section">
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
            <span>票价合计</span>
            <div>
              <strong>{{ money(selectedTotal) }}</strong>
            </div>
          </div>

          <p v-if="error" class="form-error">{{ error }}</p>

          <button
            class="btn btn-primary btn-block btn-lg"
            :disabled="!selectedSeats.length || holding"
            @click="confirmBooking"
          >
            <LoaderCircle v-if="holding" class="spin" :size="18" />
            <TicketCheck v-else :size="18" />
            {{ holding ? '正在生成订单' : auth.isLoggedIn ? '确认选座并生成订单' : '登录并选座' }}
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
