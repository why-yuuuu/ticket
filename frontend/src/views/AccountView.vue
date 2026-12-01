<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  BadgePercent,
  CircleCheck,
  CircleX,
  Clock3,
  CreditCard,
  Heart,
  LoaderCircle,
  MapPin,
  QrCode,
  Star,
  Ticket as TicketIcon,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { CouponOffer, Movie, MyCoupon, Order, Screening, Ticket } from '../api/types'
import {
  fullDateTime,
  money,
  orderStatusText,
  shortDate,
  time,
} from '../lib/format'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const route = useRoute()
const initialTab = route.query.tab
const tab = ref<'orders' | 'tickets' | 'coupons' | 'favorites'>(
  initialTab === 'tickets' || initialTab === 'coupons'
    ? initialTab : 'orders',
)
const orders = ref<Order[]>([])
const tickets = ref<Ticket[]>([])
const coupons = ref<MyCoupon[]>([])
const favorites = ref<Movie[]>([])
const offers = ref<CouponOffer[]>([])
const screenings = ref<Map<number, Screening>>(new Map())
const movies = ref<Map<number, Movie>>(new Map())
const loading = ref(true)
const acting = ref('')
const claiming = ref(0)
const error = ref('')

const visibleTickets = computed(() =>
  tickets.value.filter((ticket) => ticket.status !== 'VOID'),
)
const upcoming = computed(() => orders.value.filter((order) => order.status === 'PENDING_PAYMENT'))
const paidTotal = computed(() =>
  orders.value
    .filter((order) => ['PAID', 'TICKET_ISSUED', 'USED'].includes(order.status))
    .reduce((sum, order) => sum + order.totalAmount, 0),
)
const claimableOffers = computed(() => {
  const claimed = new Set(coupons.value.map((coupon) => coupon.templateId))
  return offers.value.filter((offer) => !claimed.has(offer.id))
})

async function load() {
  if (!auth.isLoggedIn) {
    loading.value = false
    return
  }
  loading.value = true
  error.value = ''
  try {
    const [orderList, ticketList, couponList, offerList, favoriteList] = await Promise.all([
      api.orders(),
      api.tickets(),
      api.myCoupons(),
      api.couponOffers(),
      api.favorites(),
    ])
    orders.value = orderList
    tickets.value = ticketList
    coupons.value = couponList
    offers.value = offerList
    favorites.value = favoriteList

    const screeningIds = [
      ...new Set([
        ...orderList.map((order) => order.screeningId),
        ...ticketList.map((ticket) => ticket.screeningId),
      ]),
    ]
    const loadedScreenings = await Promise.all(
      screeningIds.map(async (id) => {
        try {
          return await api.screening(id)
        } catch {
          return null
        }
      }),
    )
    const screeningMap = new Map<number, Screening>()
    loadedScreenings.forEach((item) => {
      if (item) screeningMap.set(item.id, item)
    })
    screenings.value = screeningMap

    const movieIds = [...new Set(Array.from(screeningMap.values()).map((item) => item.movieId))]
    const loadedMovies = await Promise.all(
      movieIds.map(async (id) => {
        try {
          return await api.movie(id)
        } catch {
          return null
        }
      }),
    )
    const movieMap = new Map<number, Movie>()
    loadedMovies.forEach((item) => {
      if (item) movieMap.set(item.id, item)
    })
    movies.value = movieMap
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

function screeningOf(id: number) {
  return screenings.value.get(id)
}

function movieOf(screeningId: number) {
  const screening = screeningOf(screeningId)
  return screening ? movies.value.get(screening.movieId) : undefined
}

async function pay(order: Order) {
  acting.value = order.orderNo
  try {
    await api.pay(order.orderNo)
    ui.toast('支付成功，票券已生成', 'success')
    await load()
    tab.value = 'tickets'
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    acting.value = ''
  }
}

async function cancel(order: Order) {
  acting.value = order.orderNo
  try {
    await api.cancelOrder(order.orderNo)
    ui.toast('订单已取消，座位已释放')
    await load()
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    acting.value = ''
  }
}

async function claim(offer: CouponOffer) {
  claiming.value = offer.id
  try {
    await api.claimCoupon(offer.id)
    ui.toast('优惠券已放入卡包', 'success')
    await load()
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    claiming.value = 0
  }
}

async function removeFavorite(movie: Movie) {
  try {
    await api.removeFavorite(movie.id)
    favorites.value = favorites.value.filter((item) => item.id !== movie.id)
    ui.toast('已取消收藏', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

const couponStatusText: Record<string, string> = {
  AVAILABLE: '待使用',
  LOCKED: '待支付订单占用',
  USED: '已使用',
  EXPIRED: '已过期',
}

onMounted(load)
</script>

<template>
  <div class="account-view page page-top">
    <section v-if="!auth.isLoggedIn" class="account-guest">
      <div class="account-guest-head">
        <span class="account-guest-avatar"><TicketIcon :size="27" /></span>
        <div><h1>登录幕间</h1><p>查看订单、票券和专属优惠</p></div>
        <button class="account-guest-login" @click="ui.openLogin()">立即登录</button>
      </div>
      <div class="account-guest-list">
        <div><strong>我的电影票</strong><span>查看已购电影票</span></div>
        <div><strong>优惠券</strong><span>领取影院专享优惠</span></div>
        <div><strong>观影记录</strong><span>回顾看过的电影</span></div>
      </div>
    </section>

    <template v-else>
      <header class="account-head">
        <div class="profile-block">
          <span class="profile-avatar">{{ auth.user?.nickname.slice(0, 1) }}</span>
          <div>
            <h1>{{ auth.user?.nickname }}</h1>
            <p>{{ auth.user?.phone }}</p>
          </div>
        </div>
        <div class="profile-stats">
          <div><strong>{{ tickets.length }}</strong><span>张票券</span></div>
          <div><strong>{{ orders.length }}</strong><span>笔订单</span></div>
          <div><strong>{{ money(paidTotal) }}</strong><span>累计消费</span></div>
        </div>
      </header>

      <div v-if="upcoming.length" class="pending-banner">
        <Clock3 :size="18" />
        <span>有 {{ upcoming.length }} 笔订单待支付，请在占座有效期内完成。</span>
        <button class="text-link" @click="tab = 'orders'">查看订单</button>
      </div>

      <div class="account-tabs">
        <button :class="{ active: tab === 'orders' }" @click="tab = 'orders'">
          我的订单
          <span>{{ orders.length }}</span>
        </button>
        <button :class="{ active: tab === 'tickets' }" @click="tab = 'tickets'">
          我的票券
          <span>{{ tickets.length }}</span>
        </button>
        <button :class="{ active: tab === 'coupons' }" @click="tab = 'coupons'">
          优惠券
          <span>{{ coupons.length }}</span>
        </button>
        <button :class="{ active: tab === 'favorites' }" @click="tab = 'favorites'">
          我的收藏
          <span>{{ favorites.length }}</span>
        </button>
      </div>

      <div v-if="error" class="error-banner">{{ error }}</div>
      <div v-if="loading" class="account-loading">
        <div v-for="n in 2" :key="n" class="list-skeleton"></div>
      </div>

      <div v-else-if="tab === 'orders'">
        <div v-if="!orders.length" class="empty-panel">
          <TicketIcon :size="34" />
          <h3>还没有订单</h3>
          <p>挑一部想看的电影，给今晚留一个位置。</p>
          <RouterLink to="/" class="btn btn-primary btn-sm">去看看热映</RouterLink>
        </div>
        <div v-else class="order-list">
          <article v-for="order in orders" :key="order.orderNo" class="order-card">
            <div class="order-main">
              <div class="order-poster">
                <img
                  v-if="movieOf(order.screeningId)?.posterUrl"
                  :src="movieOf(order.screeningId)?.posterUrl"
                  :alt="movieOf(order.screeningId)?.title"
                />
              </div>
              <div class="order-info">
                <div class="order-title-row">
                  <h3>{{ movieOf(order.screeningId)?.title || '电影票订单' }}</h3>
                  <span class="order-status" :class="`status-${order.status.toLowerCase()}`">
                    {{ orderStatusText[order.status] || order.status }}
                  </span>
                </div>
                <p v-if="screeningOf(order.screeningId)">
                  <MapPin :size="14" />
                  幕间影城 ·
                  {{ fullDateTime(screeningOf(order.screeningId)!.startsAt) }}
                </p>
                <div class="order-seats">
                  <span v-for="item in order.items" :key="item.seatLabel">
                    {{ item.seatLabel }}
                  </span>
                </div>
                <div class="order-meta">
                  <span>订单号 {{ order.orderNo }}</span>
                  <span>联系人 {{ order.contactName }} · {{ order.contactPhone }}</span>
                </div>
              </div>
              <div class="order-price">
                <strong>{{ money(order.totalAmount) }}</strong>
                <span v-if="order.discountAmount">已省 {{ money(order.discountAmount) }}</span>
                <span>{{ order.items.length }} 张</span>
              </div>
            </div>
            <div
              v-if="order.status === 'PENDING_PAYMENT'"
              class="order-actions"
            >
              <button
                class="btn btn-ghost btn-sm"
                :disabled="acting === order.orderNo"
                @click="cancel(order)"
              >
                取消订单
              </button>
              <button
                class="btn btn-primary btn-sm"
                :disabled="acting === order.orderNo"
                @click="pay(order)"
              >
                <LoaderCircle v-if="acting === order.orderNo" class="spin" :size="15" />
                <CreditCard v-else :size="15" />
                立即支付
              </button>
            </div>
          </article>
        </div>
      </div>

      <div v-else-if="tab === 'tickets'">
        <div v-if="!visibleTickets.length" class="empty-panel">
          <QrCode :size="34" />
          <h3>票夹还是空的</h3>
          <p>完成购票后，票券和取票码会出现在这里。</p>
          <RouterLink to="/" class="btn btn-primary btn-sm">去选一部电影</RouterLink>
        </div>
        <div v-else class="ticket-grid">
          <article
            v-for="ticket in visibleTickets"
            :key="ticket.ticketNo"
            class="film-ticket"
            :class="{ used: ticket.status === 'USED' }"
          >
            <div class="ticket-main">
              <div class="ticket-date">
                <strong>
                  {{ ticket.startsAt ? shortDate(ticket.startsAt).split('.')[1] : '--' }}
                </strong>
                <span>
                  {{ ticket.startsAt ? new Date(ticket.startsAt).getMonth() + 1 : '--' }} 月
                </span>
              </div>
              <div class="ticket-info">
                <span class="section-kicker">ADMIT ONE · 一人一票</span>
                <h3>{{ ticket.movieTitle || '电影票' }}</h3>
                <p>{{ ticket.cinemaName }}</p>
                <div class="ticket-facts">
                  <span><Clock3 :size="14" /> {{ ticket.startsAt ? time(ticket.startsAt) : '--' }}</span>
                  <span>座位 {{ ticket.seatLabel }}</span>
                  <span>{{ ticket.format }}</span>
                </div>
                <RouterLink
                  v-if="ticket.status === 'USED' && ticket.movieId"
                  :to="`/reviews?movieId=${ticket.movieId}&ticket=${ticket.ticketNo}`"
                  class="ticket-review-link"
                >
                  <Star :size="13" />
                  写下观后感
                </RouterLink>
              </div>
            </div>
            <div class="ticket-stub">
              <span class="ticket-notch top"></span>
              <span class="ticket-notch bottom"></span>
              <span class="pickup-label">取票码</span>
              <strong>{{ ticket.pickupCode }}</strong>
              <span
                class="ticket-state"
                :class="{ used: ticket.status === 'USED' }"
              >
                <CircleCheck v-if="ticket.status === 'ISSUED'" :size="14" />
                <CircleX v-else :size="14" />
                {{ ticket.status === 'ISSUED' ? '待使用' : '已核销' }}
              </span>
            </div>
            <img
              v-if="ticket.movieId && movies.get(ticket.movieId)?.posterUrl"
              class="ticket-bg"
              :src="movies.get(ticket.movieId)?.posterUrl"
              alt=""
            />
          </article>
        </div>
      </div>

      <div v-else-if="tab === 'favorites'">
        <div v-if="!favorites.length" class="empty-panel">
          <Heart :size="34" />
          <h3>还没有收藏影片</h3>
          <p>在影片详情页点一下收藏，想看的电影会留在这里。</p>
          <RouterLink to="/" class="btn btn-primary btn-sm">去看看热映</RouterLink>
        </div>
        <div v-else class="favorite-grid">
          <article v-for="movie in favorites" :key="movie.id" class="favorite-card">
            <RouterLink :to="`/movies/${movie.id}`" class="favorite-poster">
              <img v-if="movie.posterUrl" :src="movie.posterUrl" :alt="movie.title" />
            </RouterLink>
            <div class="favorite-info">
              <RouterLink :to="`/movies/${movie.id}`"><h3>{{ movie.title }}</h3></RouterLink>
              <p>{{ movie.genres?.join(' / ') || movie.genre || '正在热映' }}</p>
              <span>{{ movie.rating || '暂无评分' }} · {{ movie.durationMinutes }} 分钟</span>
            </div>
            <button class="favorite-remove" aria-label="取消收藏" @click="removeFavorite(movie)">
              <Heart :size="16" fill="currentColor" />
            </button>
          </article>
        </div>
      </div>

      <div v-else class="coupon-wallet">
        <section v-if="claimableOffers.length" class="coupon-section">
          <div class="coupon-section-head">
            <div>
              <span class="section-kicker">CLAIM A PERK</span>
              <h2>可领取优惠</h2>
            </div>
            <BadgePercent :size="21" />
          </div>
          <div class="offer-list">
            <article v-for="offer in claimableOffers" :key="offer.id" class="offer-card">
              <div class="offer-value">
                <strong>{{ money(offer.discountAmount) }}</strong>
                <span>立减</span>
              </div>
              <div class="offer-info">
                <h3>{{ offer.name }}</h3>
                <p>{{ offer.cinemaName }}</p>
                <span>满 {{ money(offer.minSpend) }} 可用 · 剩余 {{ offer.remainingStock }} 张</span>
              </div>
              <button
                class="btn btn-primary btn-sm"
                :disabled="claiming === offer.id"
                @click="claim(offer)"
              >
                <LoaderCircle v-if="claiming === offer.id" class="spin" :size="15" />
                {{ claiming === offer.id ? '领取中' : '立即领取' }}
              </button>
            </article>
          </div>
        </section>

        <section class="coupon-section">
          <div class="coupon-section-head">
            <div>
              <span class="section-kicker">MY COUPONS</span>
              <h2>我的卡包</h2>
            </div>
            <span class="coupon-count">{{ coupons.length }} 张</span>
          </div>
          <div v-if="!coupons.length" class="empty-panel coupon-empty">
            <BadgePercent :size="34" />
            <h3>卡包还是空的</h3>
            <p>上面有可领取的影院优惠，先收下一张。</p>
          </div>
          <div v-else class="wallet-grid">
            <article
              v-for="coupon in coupons"
              :key="coupon.claimId"
              class="wallet-coupon"
              :class="coupon.status.toLowerCase()"
            >
              <div class="wallet-value">
                <strong>{{ money(coupon.discountAmount) }}</strong>
                <span>满 {{ money(coupon.minSpend) }} 可用</span>
              </div>
              <div class="wallet-info">
                <h3>{{ coupon.name }}</h3>
                <p>{{ coupon.cinemaName }}</p>
                <span>{{ couponStatusText[coupon.status] || coupon.status }}</span>
              </div>
              <span class="wallet-expiry">{{ shortDate(coupon.endsAt) }} 到期</span>
            </article>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>
