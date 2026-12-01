<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowUpRight,
  Banknote,
  BarChart3,
  CalendarDays,
  CheckCircle2,
  ChevronDown,
  CircleAlert,
  Clock3,
  Download,
  MessageSquareText,
  Pencil,
  KeyRound,
  ImagePlus,
  LoaderCircle,
  MapPin,
  Eye,
  EyeOff,
  Plus,
  ScanLine,
  Search,
  Star,
  TicketCheck,
  UsersRound,
  X,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type {
  AdminCheckin,
  AdminHall,
  AdminOrder,
  AdminReview,
  AdminScreening,
  AdminScreeningSeats,
  AdminStatistics,
  Cinema,
  CouponTemplate,
  Dashboard,
  Movie,
} from '../api/types'
import { fullDateTime, localDate, money, time } from '../lib/format'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const route = useRoute()
const router = useRouter()
const cinemas = ref<Cinema[]>([])
const movies = ref<Movie[]>([])
const halls = ref<AdminHall[]>([])
const screenings = ref<AdminScreening[]>([])
const orders = ref<AdminOrder[]>([])
const checkins = ref<AdminCheckin[]>([])
const coupons = ref<CouponTemplate[]>([])
const adminMovieList = ref<Movie[]>([])
const adminReviews = ref<AdminReview[]>([])
const statistics = ref<AdminStatistics | null>(null)
const dashboard = ref<Dashboard | null>(null)
const selectedCinema = ref<number | null>(null)
const selectedDate = ref(localDate(new Date()))
const orderStatus = ref('')
const orderQuery = ref('')
const ordersAllStatuses = ref<AdminOrder[]>([])
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const pickupCode = ref('')
const checkingIn = ref(false)
const checkinError = ref('')
const checkinSuccess = ref('')
const seatMapOpen = ref(false)
const seatMapLoading = ref(false)
const seatMapData = ref<AdminScreeningSeats | null>(null)
const schedulerOpen = ref(false)
const couponOpen = ref(false)
const movieOpen = ref(false)
const posterUploading = ref(false)
const backdropUploading = ref(false)
const posterInput = ref<HTMLInputElement | null>(null)
const backdropInput = ref<HTMLInputElement | null>(null)
const hallOpen = ref(false)
const editingScreening = ref<AdminScreening | null>(null)

const scheduler = reactive({
  movieId: 0,
  hallId: 0,
  date: localDate(new Date()),
  time: '19:30',
  price: 46,
  format: '2D',
  language: '国语',
})
const couponForm = reactive({ name: '', discount: 12, minSpend: 58, stock: 100, days: 14 })
const movieForm = reactive({
  id: 0,
  title: '',
  originalTitle: '',
  synopsis: '',
  durationMinutes: 120,
  releaseDate: '',
  genre: '',
  director: '',
  cast: '',
  posterUrl: '',
  backdropUrl: '',
})
const hallForm = reactive({
  id: 0,
  name: '',
  seatRows: 8,
  seatColumns: 12,
  screenType: 'STANDARD',
})
const statisticsRange = reactive({
  from: localDate(new Date(Date.now() - 6 * 86400000)),
  to: localDate(new Date()),
})
const movieQuery = ref('')
const movieResults = computed(() => {
  const keyword = movieQuery.value.trim().toLowerCase()
  return adminMovieList.value.filter((movie) =>
    !keyword
    || movie.title.toLowerCase().includes(keyword)
    || movie.originalTitle?.toLowerCase().includes(keyword)
    || movie.genre?.toLowerCase().includes(keyword),
  )
})

const activeTab = computed(() => (typeof route.query.tab === 'string' ? route.query.tab : 'overview'))
const tabTitles: Record<string, [string, string]> = {
  overview: ['经营概览', '掌握今日经营状态，处理待办，快速进入核心操作。'],
  screenings: ['场次排片', '为授权影院创建场次、查看上座率和停售状态。'],
  movies: ['影片管理', '维护影片资料与展示状态；下架不会删除历史排片。'],
  halls: ['影厅座位', '维护影厅规模与座位模板，新场次会按模板生成座位快照。'],
  orders: ['订单管理', '按日期、状态和联系人筛选订单，查看订单与券的使用明细。'],
  checkin: ['取票核销', '核销取票码，并追踪完整核销流水。'],
  campaigns: ['营销活动', '发布和查看本影院优惠券活动。'],
  reviews: ['评论管理', '查看观众点评，并将违规点评从公开展示中隐藏。'],
  analytics: ['经营分析', '查看票房趋势、影片贡献和影厅上座率。'],
}
const pageTitle = computed(() => tabTitles[activeTab.value] ?? tabTitles.overview)
const pendingPickupOrders = computed(() =>
  ordersAllStatuses.value.filter((order) => order.status === 'TICKET_ISSUED'),
)
const pendingPaymentOrders = computed(() =>
  ordersAllStatuses.value.filter((order) => order.status === 'PENDING_PAYMENT'),
)
const selectedOrder = ref<AdminOrder | null>(null)
const orderLoading = ref(false)
const orderCheckinLoading = ref('')
const reviewModalOpen = ref(false)
const reviewModalTitle = ref('')
const upcomingScreenings = computed(() => {
  const now = Date.now()
  return screenings.value
    .filter((item) => new Date(item.startsAt).getTime() > now)
    .slice(0, 4)
})
const statusLabel: Record<string, string> = {
  PENDING_PAYMENT: '待支付',
  PAID: '已支付',
  TICKET_ISSUED: '待核销',
  USED: '已核销',
  REFUNDED: '已退款',
  CLOSED: '已关闭',
  ON_SALE: '售票中',
  CLOSED_SCREENING: '已停售',
}

const maxDailyRevenue = computed(() =>
  Math.max(1, ...(statistics.value?.daily.map((item) => item.revenueAmount) ?? [1])),
)

async function loadCinemas() {
  if (!auth.isLoggedIn) {
    loading.value = false
    return
  }
  try {
    const [cinemaList, movieList] = await Promise.all([api.myCinemas(), api.movies()])
    cinemas.value = cinemaList
    movies.value = movieList
    selectedCinema.value = cinemaList[0]?.id ?? null
    if (selectedCinema.value) {
      scheduler.movieId = movies.value[0]?.id ?? 0
      halls.value = await api.adminHalls(selectedCinema.value)
      scheduler.hallId = halls.value[0]?.id ?? 0
    }
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function refresh() {
  if (!selectedCinema.value) return
  refreshing.value = true
  error.value = ''
  try {
    const cinemaId = selectedCinema.value
    const [stats, screeningList, orderList, checkinList, couponList] = await Promise.all([
      api.dashboard(cinemaId, selectedDate.value),
      api.adminScreenings(cinemaId, selectedDate.value),
      api.adminOrders(cinemaId, {
        date: selectedDate.value,
        status: orderStatus.value || undefined,
        q: orderQuery.value || undefined,
      }),
      api.adminCheckins(cinemaId),
      api.adminCoupons(cinemaId),
    ])
    dashboard.value = stats
    screenings.value = screeningList
    orders.value = orderList
    if (!orderStatus.value && !orderQuery.value) {
      ordersAllStatuses.value = orderList
    }
    checkins.value = checkinList
    coupons.value = couponList
    if (activeTab.value === 'reviews') {
      adminReviews.value = await api.adminReviews(cinemaId)
    }
    if (activeTab.value === 'analytics') {
      statistics.value = await api.adminStatistics(
        cinemaId,
        statisticsRange.from,
        statisticsRange.to,
      )
    }
    if (activeTab.value === 'movies') {
      adminMovieList.value = await api.adminMovies()
    }
  } catch (err) {
    error.value = apiError(err)
  } finally {
    refreshing.value = false
  }
}

async function changeCinema(event: Event) {
  selectedCinema.value = Number((event.target as HTMLSelectElement).value)
  halls.value = await api.adminHalls(selectedCinema.value).catch(() => [])
  scheduler.hallId = halls.value[0]?.id ?? 0
  await refresh()
}

function isoLocal(date: string, clock: string) {
  return `${date}T${clock}:00`
}

async function closeScreening(item: AdminScreening) {
  if (!selectedCinema.value) return
  try {
    await api.closeScreening(selectedCinema.value, item.id)
    await refresh()
    ui.toast('场次已停售', 'neutral')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

async function openScreeningSeats(item: AdminScreening) {
  if (!selectedCinema.value) return
  seatMapOpen.value = true
  seatMapLoading.value = true
  seatMapData.value = null
  try {
    seatMapData.value = await api.adminScreeningSeats(selectedCinema.value, item.id)
  } catch (err) {
    ui.toast(apiError(err), 'error')
    seatMapOpen.value = false
  } finally {
    seatMapLoading.value = false
  }
}

function openScheduler() {
  editingScreening.value = null
  scheduler.movieId = movies.value[0]?.id ?? 0
  scheduler.hallId = halls.value[0]?.id ?? 0
  scheduler.date = selectedDate.value
  scheduler.time = '19:30'
  scheduler.price = 46
  scheduler.format = '2D'
  scheduler.language = '国语'
  schedulerOpen.value = true
}

function editScreening(item: AdminScreening) {
  editingScreening.value = item
  scheduler.movieId = item.movieId
  scheduler.hallId = item.hallId
  scheduler.date = localDate(new Date(item.startsAt))
  scheduler.time = item.startsAt.slice(11, 16)
  scheduler.price = item.basePrice / 100
  scheduler.format = item.format
  scheduler.language = item.language || '国语'
  schedulerOpen.value = true
}

async function saveScreening() {
  if (!selectedCinema.value) return
  if (!scheduler.movieId || !scheduler.hallId) {
    ui.toast('请选择影片和影厅', 'error')
    return
  }
  try {
    const payload = {
      movieId: scheduler.movieId,
      hallId: scheduler.hallId,
      startsAt: isoLocal(scheduler.date, scheduler.time),
      basePrice: Math.round(scheduler.price * 100),
      format: scheduler.format,
      language: scheduler.language,
    }
    if (editingScreening.value) {
      await api.updateScreening(selectedCinema.value, editingScreening.value.id, payload)
      ui.toast('场次信息已更新', 'success')
    } else {
      await api.createScreening(selectedCinema.value, payload)
      ui.toast('场次已创建，座位快照已生成', 'success')
    }
    schedulerOpen.value = false
    editingScreening.value = null
    selectedDate.value = scheduler.date
    await refresh()
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

function openMovie(movie?: Movie) {
  movieForm.id = movie?.id ?? 0
  movieForm.title = movie?.title ?? ''
  movieForm.originalTitle = movie?.originalTitle ?? ''
  movieForm.synopsis = movie?.synopsis ?? ''
  movieForm.durationMinutes = movie?.durationMinutes ?? 120
  movieForm.releaseDate = movie?.releaseDate ?? ''
  movieForm.genre = movie?.genre ?? ''
  movieForm.director = movie?.director ?? ''
  movieForm.cast = movie?.castMembers ?? ''
  movieForm.posterUrl = movie?.posterUrl ?? ''
  movieForm.backdropUrl = movie?.backdropUrl ?? ''
  movieOpen.value = true
}

async function saveMovie() {
  const payload = {
    title: movieForm.title.trim(),
    originalTitle: movieForm.originalTitle.trim(),
    synopsis: movieForm.synopsis.trim(),
    durationMinutes: movieForm.durationMinutes,
    releaseDate: movieForm.releaseDate,
    genre: movieForm.genre,
    director: movieForm.director,
    cast: movieForm.cast,
    posterUrl: movieForm.posterUrl,
    backdropUrl: movieForm.backdropUrl,
  }
  try {
    if (movieForm.id) {
      await api.updateMovie(movieForm.id, payload)
      ui.toast('影片资料已更新', 'success')
    } else {
      await api.createMovie(payload)
      ui.toast('影片已创建', 'success')
    }
    movieOpen.value = false
    await refresh()
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

function chooseImage(kind: 'poster' | 'backdrop') {
  const input = kind === 'poster' ? posterInput.value : backdropInput.value
  input?.click()
}

async function uploadImage(event: Event, kind: 'poster' | 'backdrop') {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const uploading = kind === 'poster' ? posterUploading : backdropUploading
  uploading.value = true
  try {
    const result = await api.uploadMovieImage(file)
    if (kind === 'poster') movieForm.posterUrl = result.url
    else movieForm.backdropUrl = result.url
    ui.toast('图片已上传，保存影片后生效', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    uploading.value = false
    input.value = ''
  }
}

async function toggleMovieStatus(movie: Movie) {
  try {
    await api.updateMovieStatus(
      movie.id,
      movie.status === 'OFFLINE' ? 'SHOWING' : 'OFFLINE',
    )
    await refresh()
    ui.toast(movie.status === 'OFFLINE' ? '影片已重新展示' : '影片已下架', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

function openHall(hall?: AdminHall) {
  hallForm.id = hall?.id ?? 0
  hallForm.name = hall?.name ?? ''
  hallForm.seatRows = hall?.seatRows ?? 8
  hallForm.seatColumns = hall?.seatColumns ?? 12
  hallForm.screenType = hall?.screenType ?? 'STANDARD'
  hallOpen.value = true
}

async function saveHall() {
  if (!selectedCinema.value) return
  try {
    const payload = {
      name: hallForm.name.trim(),
      seatRows: hallForm.seatRows,
      seatColumns: hallForm.seatColumns,
      screenType: hallForm.screenType,
    }
    if (hallForm.id) {
      await api.updateHall(selectedCinema.value, hallForm.id, payload)
      ui.toast('影厅信息已更新', 'success')
    } else {
      await api.createHall(selectedCinema.value, payload)
      ui.toast('影厅与座位模板已创建', 'success')
    }
    hallOpen.value = false
    halls.value = await api.adminHalls(selectedCinema.value)
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

async function toggleReview(review: AdminReview) {
  if (!selectedCinema.value) return
  try {
    const status = review.status === 'ACTIVE' ? 'HIDDEN' : 'ACTIVE'
    await api.updateReviewStatus(selectedCinema.value, review.id, status)
    adminReviews.value = await api.adminReviews(selectedCinema.value)
    ui.toast(status === 'HIDDEN' ? '点评已隐藏' : '点评已恢复展示', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

async function showMovieReviews(movie: Movie) {
  reviewModalTitle.value = movie.title
  reviewModalOpen.value = true
  adminReviews.value = await api.adminReviews(selectedCinema.value!, movie.id).catch(() => [])
}

async function loadStatistics() {
  if (!selectedCinema.value) return
  try {
    statistics.value = await api.adminStatistics(
      selectedCinema.value,
      statisticsRange.from,
      statisticsRange.to,
    )
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

async function checkin() {
  if (!pickupCode.value.trim() || !selectedCinema.value) return
  checkingIn.value = true
  checkinError.value = ''
  checkinSuccess.value = ''
  try {
    const result = await api.checkin(pickupCode.value.trim(), selectedCinema.value)
    checkinSuccess.value = result.ticketNo
    pickupCode.value = ''
    await refresh()
    ui.toast('核销成功', 'success')
  } catch (err) {
    checkinError.value = apiError(err)
  } finally {
    checkingIn.value = false
  }
}

async function openOrder(order: AdminOrder) {
  if (!selectedCinema.value) return
  orderLoading.value = true
  try {
    selectedOrder.value = await api.adminOrder(selectedCinema.value, order.orderNo)
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    orderLoading.value = false
  }
}

async function checkinPendingOrder(order: AdminOrder) {
  if (!selectedCinema.value) return
  orderCheckinLoading.value = order.orderNo
  try {
    await api.checkinOrder(order.orderNo, selectedCinema.value)
    selectedOrder.value = null
    await refresh()
    ui.toast('订单内票券已全部核销', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    orderCheckinLoading.value = ''
  }
}

async function createCoupon() {
  if (!selectedCinema.value || !couponForm.name.trim()) {
    ui.toast('请填写活动名称', 'error')
    return
  }
  const start = new Date()
  const end = new Date(start)
  end.setDate(end.getDate() + couponForm.days)
  try {
    await api.createCoupon(selectedCinema.value, {
      name: couponForm.name.trim(),
      discountAmount: Math.round(couponForm.discount * 100),
      minSpend: Math.round(couponForm.minSpend * 100),
      totalStock: couponForm.stock,
      startsAt: isoLocal(localDate(start), start.toTimeString().slice(0, 8)),
      endsAt: isoLocal(localDate(end), end.toTimeString().slice(0, 8)),
    })
    couponForm.name = ''
    couponOpen.value = false
    coupons.value = await api.adminCoupons(selectedCinema.value)
    ui.toast('优惠券活动已发布', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
}

function exportOrders() {
  const rows = [
    ['订单号', '影片', '状态', '座位', '联系人', '手机号', '实付金额', '下单时间'],
    ...orders.value.map((order) => [
      order.orderNo,
      order.movieTitle ?? '',
      statusLabel[order.status] ?? order.status,
      order.seats.join('/'),
      order.contactName,
      order.contactPhone,
      (order.totalAmount / 100).toFixed(2),
      order.createdAt ?? '',
    ]),
  ]
  const csv = `\ufeff${rows.map((row) => row.map(cell => `"${String(cell).replaceAll('"', '""')}"`).join(',')).join('\n')}`
  const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
  const link = document.createElement('a')
  link.href = url
  link.download = `orders-${selectedDate.value}.csv`
  link.click()
  URL.revokeObjectURL(url)
}

watch(
  () => auth.isLoggedIn,
  (loggedIn) => {
    if (loggedIn) loadCinemas()
  },
  { immediate: true },
)
watch(
  () => route.query.status,
  (status) => {
    if (typeof status === 'string') orderStatus.value = status
  },
)
watch(
  () => route.query.tab,
  async (tab) => {
    if (typeof tab !== 'string') return
    if (tab !== 'orders') orderStatus.value = ''
    if (!selectedCinema.value) return
    if (tab === 'movies') {
      adminMovieList.value = await api.adminMovies().catch(() => [])
    } else if (tab === 'halls') {
      halls.value = await api.adminHalls(selectedCinema.value).catch(() => halls.value)
    } else if (tab === 'reviews') {
      adminReviews.value = await api.adminReviews(selectedCinema.value).catch(() => [])
    } else if (tab === 'analytics') {
      await loadStatistics()
    }
  },
)
watch([selectedCinema, selectedDate, orderStatus], refresh)
</script>

<template>
  <div class="ops-dashboard">
    <section v-if="!auth.isLoggedIn" class="ops-gate">
      <span><KeyRound :size="27" /></span>
      <h1>登录运营工作台</h1>
      <p>运营端只对已绑定影院的运营账号开放。</p>
      <button class="ops-button primary" @click="ui.openLogin()">登录</button>
    </section>
    <div v-else-if="loading" class="ops-gate"><LoaderCircle class="spin" :size="25" /></div>
    <section v-else-if="!cinemas.length" class="ops-gate">
      <span><KeyRound :size="27" /></span>
      <h1>当前账号没有影院权限</h1>
      <p>请使用影院运营账号，或为账号配置影院范围。</p>
    </section>

    <template v-else>
      <header class="ops-page-head">
        <div>
          <span class="ops-overline">CINEMA OPERATIONS</span>
          <h1>{{ pageTitle[0] }}</h1>
          <p>{{ pageTitle[1] }}</p>
        </div>
        <div class="ops-head-actions">
          <label class="ops-select">
            <MapPin :size="15" />
            <select :value="selectedCinema ?? ''" :disabled="cinemas.length <= 1" @change="changeCinema">
              <option v-for="cinema in cinemas" :key="cinema.id" :value="cinema.id">{{ cinema.name }}</option>
            </select>
            <ChevronDown :size="14" />
          </label>
          <label class="ops-date">
            <CalendarDays :size="15" />
            <input v-model="selectedDate" type="date" />
          </label>
        </div>
      </header>

      <div v-if="error" class="ops-alert"><CircleAlert :size="16" /> {{ error }}</div>

      <template v-if="activeTab === 'overview'">
        <div class="ops-quick-actions">
          <button class="ops-button primary" @click="openScheduler"><Plus :size="15" /> 新增排片</button>
          <button class="ops-button ghost" @click="exportOrders"><Download :size="15" /> 导出今日报表</button>
          <button class="ops-button ghost" @click="router.push('/ops?tab=checkin')"><ScanLine :size="15" /> 去核销</button>
        </div>
        <div class="ops-metric-grid">
          <article class="ops-metric">
            <div><span class="ops-metric-icon coral"><Banknote :size="19" /></span><span>票房收入</span></div>
            <strong>{{ money(dashboard?.revenueAmount) }}</strong>
            <p>今日已售座位 {{ dashboard?.soldSeatCount ?? 0 }} 个</p>
          </article>
          <article class="ops-metric">
            <div><span class="ops-metric-icon blue"><UsersRound :size="19" /></span><span>上座率</span></div>
            <strong>{{ dashboard?.metrics.occupancyRate ?? 0 }}<small>%</small></strong>
            <p>{{ dashboard?.screeningCount ?? 0 }} 个场次</p>
          </article>
          <article class="ops-metric">
            <div><span class="ops-metric-icon amber"><TicketCheck :size="19" /></span><span>待核销</span></div>
            <strong>{{ dashboard?.metrics.pendingPickupCount ?? 0 }}<small>张</small></strong>
            <p>已出票、尚未入场</p>
          </article>
          <article class="ops-metric">
            <div><span class="ops-metric-icon green"><Clock3 :size="19" /></span><span>待支付订单</span></div>
            <strong>{{ dashboard?.metrics.pendingPaymentCount ?? 0 }}<small>笔</small></strong>
            <p>其中 {{ dashboard?.metrics.expiredPaymentCount ?? 0 }} 笔已超时</p>
          </article>
        </div>

        <div class="ops-overview-grid">
          <section class="ops-card ops-orders-card">
            <div class="ops-card-head">
              <div><h2>最近订单</h2><p>今日订单与核销状态</p></div>
              <button class="ops-link" @click="$router.push('/ops?tab=orders')">查看全部 <ArrowUpRight :size="14" /></button>
            </div>
            <div v-if="!orders.length" class="ops-empty">今天还没有订单</div>
            <div v-else class="ops-table">
              <div class="ops-table-head"><span>订单</span><span>影片 / 场次</span><span>座位</span><span>金额</span><span>状态</span></div>
              <div
                v-for="order in orders.slice(0, 6)"
                :key="order.orderNo"
                class="ops-table-row is-clickable"
                @click="openOrder(order)"
              >
                <span><strong>{{ order.orderNo.slice(-8) }}</strong><small>{{ order.contactName }}</small></span>
                <span><strong>{{ order.movieTitle || '影片' }}</strong><small>{{ order.startsAt ? fullDateTime(order.startsAt) : '--' }}</small></span>
                <span>{{ order.seats.join('、') || '--' }}</span>
                <span>{{ money(order.totalAmount) }}</span>
                <span><i class="ops-status" :data-status="order.status">{{ statusLabel[order.status] || order.status }}</i></span>
              </div>
            </div>
          </section>

          <section class="ops-card ops-todo-card">
            <div class="ops-card-head"><div><h2>今日待办</h2><p>先处理影响观众体验的事</p></div></div>
            <button
              class="todo-row"
              @click="pendingPickupOrders[0] ? openOrder(pendingPickupOrders[0]) : $router.push('/ops?tab=orders&status=TICKET_ISSUED')"
            >
              <span class="todo-icon coral"><ScanLine :size="18" /></span>
              <div><strong>{{ pendingPickupOrders.length }} 笔待核销</strong><span>已支付待入场</span></div>
              <ArrowUpRight :size="15" />
            </button>
            <button class="todo-row" @click="orderStatus = 'PENDING_PAYMENT'; $router.push('/ops?tab=orders')">
              <span class="todo-icon amber"><Clock3 :size="18" /></span>
              <div><strong>{{ pendingPaymentOrders.length }} 笔待支付</strong><span>超时会自动释放座位</span></div>
              <ArrowUpRight :size="15" />
            </button>
            <div class="todo-row static">
              <span class="todo-icon blue"><CircleAlert :size="18" /></span>
              <div><strong>{{ upcomingScreenings.length }} 场即将开场</strong><span>{{ upcomingScreenings[0] ? time(upcomingScreenings[0].startsAt) + ' · ' + upcomingScreenings[0].movieTitle : '今日暂无后续场次' }}</span></div>
            </div>
          </section>
        </div>

        <section class="ops-card">
          <div class="ops-card-head">
            <div><h2>即将开场</h2><p>今日场次与上座情况</p></div>
            <button class="ops-link" @click="$router.push('/ops?tab=screenings')">排片管理 <ArrowUpRight :size="14" /></button>
          </div>
          <div v-if="!upcomingScreenings.length" class="ops-empty">今天暂无后续场次</div>
          <div v-else class="upcoming-list">
            <article v-for="item in upcomingScreenings" :key="item.id">
              <div class="upcoming-time"><strong>{{ time(item.startsAt) }}</strong><span>{{ item.format }}</span></div>
              <div class="upcoming-main"><strong>{{ item.movieTitle }}</strong><span>{{ item.hallName }} · {{ item.soldCount }} / {{ item.seatCount }} 座</span></div>
              <div class="occupancy-bar"><span :style="{ width: `${item.occupancyRate}%` }"></span></div>
              <strong class="occupancy-value">{{ item.occupancyRate }}%</strong>
            </article>
          </div>
        </section>
      </template>

      <template v-else-if="activeTab === 'screenings'">
        <div class="ops-toolbar">
          <div class="ops-toolbar-info"><strong>{{ screenings.length }}</strong> 个场次 <span>·</span> {{ selectedDate }}</div>
          <button class="ops-button primary" @click="openScheduler"><Plus :size="16" /> 新增场次</button>
        </div>
        <section class="ops-card">
          <div v-if="!screenings.length" class="ops-empty">暂无场次，创建第一场排片</div>
          <div v-else class="screening-manage-list">
            <article v-for="item in screenings" :key="item.id" class="screening-manage-row">
              <div class="screening-manage-time"><strong>{{ time(item.startsAt) }}</strong><span>{{ item.format }}</span></div>
              <div class="screening-manage-main"><strong>{{ item.movieTitle }}</strong><span>{{ item.hallName }} · {{ money(item.basePrice) }} 起</span></div>
              <div class="screening-manage-capacity"><span>已售 {{ item.soldCount }} / {{ item.seatCount }}</span><div class="occupancy-bar"><span :style="{ width: `${item.occupancyRate}%` }"></span></div></div>
              <i class="ops-status" :data-status="item.status">{{ item.status === 'ON_SALE' ? '售票中' : '已停售' }}</i>
              <div class="ops-row-actions">
                <button class="ops-icon-button" title="查看场次座位图" aria-label="查看场次座位图" @click="openScreeningSeats(item)">
                  <UsersRound :size="15" />
                </button>
                <button v-if="item.status === 'ON_SALE'" class="ops-icon-button" title="编辑未售出场次" @click="editScreening(item)"><Pencil :size="15" /></button>
                <button v-if="item.status === 'ON_SALE'" class="ops-icon-button" title="停售" @click="closeScreening(item)"><X :size="16" /></button>
              </div>
            </article>
          </div>
        </section>
      </template>

      <template v-else-if="activeTab === 'movies'">
        <div class="ops-toolbar">
          <div class="ops-filter-row">
            <label class="ops-search"><Search :size="15" /><input v-model="movieQuery" placeholder="搜索片名、外文名或类型" /></label>
            <div class="ops-toolbar-info"><strong>{{ movieResults.length }}</strong> 部影片</div>
          </div>
          <button class="ops-button primary" @click="openMovie()"><Plus :size="16" /> 新增影片</button>
        </div>
        <section class="ops-card">
          <div v-if="!movieResults.length" class="ops-empty">没有匹配的影片</div>
          <div v-else class="movie-manage-list">
            <article v-for="movie in movieResults" :key="movie.id">
              <img v-if="movie.posterUrl" :src="movie.posterUrl" :alt="movie.title" />
              <div class="movie-manage-info">
                <div class="movie-manage-title">
                  <strong>{{ movie.title }}</strong>
                  <i class="ops-status" :data-status="movie.status">
                    {{ movie.status === 'OFFLINE' ? '已下架' : movie.status === 'UPCOMING' ? '即将上映' : '展示中' }}
                  </i>
                </div>
                <span>{{ movie.originalTitle }} · {{ movie.durationMinutes }} 分钟</span>
                <small>{{ movie.director || '导演待补充' }} · {{ movie.genre || '类型待补充' }}</small>
              </div>
              <div class="ops-row-actions">
                <button class="ops-icon-button" title="编辑影片" aria-label="编辑影片" @click="openMovie(movie)"><Pencil :size="15" /></button>
                <button class="ops-icon-button" title="查看本片影评" aria-label="查看本片影评" @click="showMovieReviews(movie)"><MessageSquareText :size="15" /></button>
                <button class="ops-icon-button" :title="movie.status === 'OFFLINE' ? '上架' : '下架'" :aria-label="movie.status === 'OFFLINE' ? '上架影片' : '下架影片'" @click="toggleMovieStatus(movie)">
                  <EyeOff v-if="movie.status !== 'OFFLINE'" :size="15" />
                  <Eye v-else :size="15" />
                </button>
              </div>
            </article>
          </div>
        </section>
      </template>

      <template v-else-if="activeTab === 'halls'">
        <div class="ops-toolbar">
          <div class="ops-toolbar-info"><strong>{{ halls.length }}</strong> 个影厅 <span>·</span> 座位模板共 {{ halls.reduce((total, hall) => total + hall.seatCount, 0) }} 座</div>
          <button class="ops-button primary" @click="openHall()"><Plus :size="16" /> 新增影厅</button>
        </div>
        <section class="ops-card">
          <div v-if="!halls.length" class="ops-empty">还没有可用影厅</div>
          <div v-else class="hall-manage-grid">
            <article v-for="hall in halls" :key="hall.id">
              <div class="hall-preview" :style="{ '--hall-cols': hall.seatColumns }">
                <i v-for="seat in Math.min(hall.seatCount, 48)" :key="seat"></i>
              </div>
              <div class="hall-manage-head">
                <div><strong>{{ hall.name }}</strong><span>{{ hall.seatRows }} 行 × {{ hall.seatColumns }} 列</span></div>
                <i class="ops-status">{{ hall.screenType }}</i>
              </div>
              <div class="hall-manage-foot">
                <span>{{ hall.seatCount }} 座 · 前两排为优选座位</span>
                <button class="ops-icon-button" title="编辑影厅" @click="openHall(hall)"><Pencil :size="15" /></button>
              </div>
            </article>
          </div>
        </section>
      </template>

      <template v-else-if="activeTab === 'orders'">
        <div class="ops-toolbar">
          <div class="ops-filter-row">
            <label class="ops-search"><Search :size="15" /><input v-model="orderQuery" placeholder="订单号或手机号" @keyup.enter="refresh" /></label>
            <select v-model="orderStatus" class="ops-filter-select">
              <option value="">全部状态</option>
              <option value="PENDING_PAYMENT">待支付</option>
              <option value="TICKET_ISSUED">待核销</option>
              <option value="USED">已核销</option>
              <option value="REFUNDED">已退款</option>
              <option value="CLOSED">已关闭</option>
            </select>
            <button class="ops-button ghost" @click="refresh">筛选</button>
          </div>
          <button class="ops-button ghost" @click="exportOrders"><Download :size="15" /> 导出报表</button>
        </div>
        <section class="ops-card">
          <div v-if="!orders.length" class="ops-empty">没有符合条件的订单</div>
          <div v-else class="ops-table orders-table">
            <div class="ops-table-head"><span>订单 / 联系人</span><span>影片 / 场次</span><span>座位</span><span>金额</span><span>状态</span></div>
            <div
              v-for="order in orders"
              :key="order.orderNo"
              class="ops-table-row is-clickable"
              @click="openOrder(order)"
            >
              <span><strong>{{ order.orderNo }}</strong><small>{{ order.contactName }} · {{ order.contactPhone }}</small></span>
              <span><strong>{{ order.movieTitle || '影片' }}</strong><small>{{ order.startsAt ? fullDateTime(order.startsAt) : '--' }}</small></span>
              <span>{{ order.seats.join('、') || '--' }}</span>
              <span><strong>{{ money(order.totalAmount) }}</strong><small v-if="order.discountAmount">券减 {{ money(order.discountAmount) }}</small></span>
              <span><i class="ops-status" :data-status="order.status">{{ statusLabel[order.status] || order.status }}</i></span>
            </div>
          </div>
        </section>
      </template>

      <template v-else-if="activeTab === 'checkin'">
        <div class="checkin-layout">
          <section class="ops-card checkin-console">
            <div class="ops-card-head"><div><h2>输入取票码</h2><p>取票码为票夹中展示的 8 位数字</p></div><ScanLine :size="21" /></div>
            <form @submit.prevent="checkin">
              <input v-model="pickupCode" inputmode="numeric" maxlength="8" placeholder="输入 8 位取票码" />
              <button class="ops-button primary" :disabled="checkingIn || !pickupCode"><LoaderCircle v-if="checkingIn" class="spin" :size="16" /><ScanLine v-else :size="16" />确认核销</button>
            </form>
            <div v-if="checkinSuccess" class="checkin-result success"><CheckCircle2 :size="18" /><span>核销成功 · {{ checkinSuccess }}</span></div>
            <div v-if="checkinError" class="checkin-result error"><CircleAlert :size="18" /><span>{{ checkinError }}</span></div>
            <div class="checkin-tip"><strong>核销规则</strong><p>重复核销返回 409，跨影院核销返回 403。每次操作均写入核销流水。</p></div>
          </section>
          <section class="ops-card">
            <div class="ops-card-head"><div><h2>最近核销</h2><p>最近 100 条记录</p></div></div>
            <div v-if="!checkins.length" class="ops-empty">暂无核销记录</div>
            <div v-else class="checkin-log">
              <div v-for="item in checkins" :key="`${item.ticketNo}-${item.checkedAt}`">
                <span class="checkin-log-icon"><CheckCircle2 :size="15" /></span>
                <div><strong>{{ item.movieTitle }} · {{ item.seatLabel }}</strong><span>{{ item.ticketNo }} · {{ item.operatorName }}</span></div>
                <time>{{ item.checkedAt ? fullDateTime(item.checkedAt) : '--' }}</time>
              </div>
            </div>
          </section>
        </div>
      </template>

      <template v-else-if="activeTab === 'campaigns'">
        <div class="ops-toolbar"><div class="ops-toolbar-info"><strong>{{ coupons.length }}</strong> 个活动</div><button class="ops-button primary" @click="couponOpen = true"><Plus :size="16" /> 发布优惠券</button></div>
        <section class="ops-card">
          <div v-if="!coupons.length" class="ops-empty">还没有优惠券活动</div>
          <div v-else class="coupon-manage-list">
            <article v-for="item in coupons" :key="item.id">
              <span class="coupon-manage-value">{{ money(item.discountAmount) }}</span>
              <div><strong>{{ item.name }}</strong><span>满 {{ money(item.minSpend) }} 可用 · {{ fullDateTime(item.endsAt) }} 截止</span></div>
              <div class="coupon-stock"><strong>{{ item.remainingStock }}</strong><span>/ {{ item.totalStock }} 张</span></div>
              <i class="ops-status" :data-status="item.status">{{ item.status === 'ACTIVE' ? '进行中' : '已结束' }}</i>
            </article>
          </div>
        </section>
      </template>

      <template v-else-if="activeTab === 'reviews'">
        <div class="ops-toolbar">
          <div class="ops-toolbar-info"><strong>{{ adminReviews.filter((review) => review.status === 'ACTIVE').length }}</strong> 条公开展示中的点评</div>
        </div>
        <section class="ops-card">
          <div v-if="!adminReviews.length" class="ops-empty">本影院还没有观众点评</div>
          <div v-else class="review-manage-list">
            <article v-for="review in adminReviews" :key="review.id" :class="{ hidden: review.status === 'HIDDEN' }">
              <div class="review-manage-head">
                <div><strong>{{ review.movieTitle }}</strong><span><Star :size="12" fill="currentColor" /> {{ review.rating }} 星</span></div>
                <span>{{ fullDateTime(review.createdAt) }}</span>
              </div>
              <p>{{ review.content }}</p>
              <div class="review-manage-foot">
                <i class="ops-status" :data-status="review.status">{{ review.status === 'ACTIVE' ? '公开中' : '已隐藏' }}</i>
                <button class="ops-button ghost" @click="toggleReview(review)">
                  {{ review.status === 'ACTIVE' ? '隐藏点评' : '恢复展示' }}
                </button>
              </div>
            </article>
          </div>
        </section>
      </template>

      <template v-else-if="activeTab === 'analytics'">
        <div class="ops-toolbar">
          <div class="ops-filter-row">
            <label class="ops-date"><CalendarDays :size="15" /><input v-model="statisticsRange.from" type="date" /></label>
            <span class="ops-range-divider">至</span>
            <label class="ops-date"><CalendarDays :size="15" /><input v-model="statisticsRange.to" type="date" /></label>
            <button class="ops-button ghost" @click="loadStatistics">更新</button>
          </div>
        </div>
        <div class="analytics-summary">
          <article><span>区间票房</span><strong>{{ money(statistics?.revenueAmount) }}</strong></article>
          <article><span>售出票券</span><strong>{{ statistics?.ticketCount ?? 0 }}<small>张</small></strong></article>
          <article><span>有票房影片</span><strong>{{ statistics?.movies.length ?? 0 }}<small>部</small></strong></article>
        </div>
        <div class="analytics-grid">
          <section class="ops-card">
            <div class="ops-card-head"><div><h2>票房趋势</h2><p>{{ statistics?.from }} 至 {{ statistics?.to }}</p></div><BarChart3 :size="19" /></div>
            <div v-if="!statistics?.daily.length" class="ops-empty">暂无票房数据</div>
            <div v-else class="revenue-chart">
              <article v-for="day in statistics.daily" :key="day.date">
                <div class="revenue-bar"><i :style="{ height: `${Math.max(4, day.revenueAmount / maxDailyRevenue * 100)}%` }"></i></div>
                <strong>{{ money(day.revenueAmount) }}</strong>
                <span>{{ day.date.slice(5) }}</span>
              </article>
            </div>
          </section>
          <section class="ops-card">
            <div class="ops-card-head"><div><h2>影片票房</h2><p>按实付金额排序</p></div></div>
            <div v-if="!statistics?.movies.length" class="ops-empty">暂无影片票房</div>
            <div v-else class="ranking-list">
              <div v-for="(movie, index) in statistics.movies" :key="movie.title">
                <span>{{ String(index + 1).padStart(2, '0') }}</span>
                <strong>{{ movie.title }}</strong>
                <i><b :style="{ width: `${movie.revenueAmount / Math.max(1, statistics.movies[0].revenueAmount) * 100}%` }"></b></i>
                <em>{{ money(movie.revenueAmount) }}</em>
              </div>
            </div>
          </section>
        </div>
        <section class="ops-card analytics-halls">
          <div class="ops-card-head"><div><h2>影厅上座率</h2><p>按所选日期范围内场次座位快照计算</p></div></div>
          <div v-if="!statistics?.halls.length" class="ops-empty">暂无影厅数据</div>
          <div v-else class="hall-occupancy-list">
            <article v-for="hall in statistics.halls" :key="hall.hallName">
              <strong>{{ hall.hallName }}</strong>
              <span>{{ hall.soldCount }} / {{ hall.capacity }} 座</span>
              <div class="occupancy-bar"><i :style="{ width: `${hall.occupancyRate}%` }"></i></div>
              <em>{{ hall.occupancyRate }}%</em>
            </article>
          </div>
        </section>
      </template>
    </template>

    <div v-if="schedulerOpen" class="ops-modal-backdrop" @click.self="schedulerOpen = false">
      <form class="ops-modal" @submit.prevent="saveScreening">
        <div class="ops-modal-head"><div><span class="ops-overline">{{ editingScreening ? 'EDIT SCREENING' : 'NEW SCREENING' }}</span><h2>{{ editingScreening ? '编辑场次' : '新增场次' }}</h2></div><button type="button" class="ops-icon-button" @click="schedulerOpen = false"><X :size="18" /></button></div>
        <div class="ops-form-grid">
          <label class="ops-field wide"><span>影片</span><select v-model="scheduler.movieId"><option v-for="movie in movies" :key="movie.id" :value="movie.id">{{ movie.title }} · {{ movie.durationMinutes }} 分钟</option></select></label>
          <label class="ops-field"><span>影厅</span><select v-model="scheduler.hallId"><option v-for="hall in halls" :key="hall.id" :value="hall.id">{{ hall.name }} · {{ hall.seatCount }} 座</option></select></label>
          <label class="ops-field"><span>开场日期</span><input v-model="scheduler.date" type="date" /></label>
          <label class="ops-field"><span>开场时间</span><input v-model="scheduler.time" type="time" /></label>
          <label class="ops-field"><span>票价（元）</span><input v-model.number="scheduler.price" type="number" min="1" step="1" /></label>
          <label class="ops-field"><span>制式</span><select v-model="scheduler.format"><option>2D</option><option>IMAX</option><option>3D</option></select></label>
          <label class="ops-field"><span>语言</span><select v-model="scheduler.language"><option>国语</option><option>英语</option></select></label>
        </div>
        <p class="ops-modal-note">结束时间按影片时长自动计算。已产生售票的场次不能修改关键字段，只能停售。</p>
        <div class="ops-modal-actions"><button type="button" class="ops-button ghost" @click="schedulerOpen = false">取消</button><button class="ops-button primary" type="submit">{{ editingScreening ? '保存修改' : '创建场次' }}</button></div>
      </form>
    </div>

    <div v-if="couponOpen" class="ops-modal-backdrop" @click.self="couponOpen = false">
      <form class="ops-modal" @submit.prevent="createCoupon">
        <div class="ops-modal-head"><div><span class="ops-overline">NEW CAMPAIGN</span><h2>发布优惠券</h2></div><button type="button" class="ops-icon-button" @click="couponOpen = false"><X :size="18" /></button></div>
        <div class="ops-form-grid">
          <label class="ops-field wide"><span>活动名称</span><input v-model="couponForm.name" placeholder="例如：周末观影立减" /></label>
          <label class="ops-field"><span>立减金额（元）</span><input v-model.number="couponForm.discount" type="number" min="1" /></label>
          <label class="ops-field"><span>使用门槛（元）</span><input v-model.number="couponForm.minSpend" type="number" min="0" /></label>
          <label class="ops-field"><span>发放库存</span><input v-model.number="couponForm.stock" type="number" min="1" /></label>
          <label class="ops-field"><span>有效天数</span><input v-model.number="couponForm.days" type="number" min="1" max="90" /></label>
        </div>
        <div class="ops-modal-actions"><button type="button" class="ops-button ghost" @click="couponOpen = false">取消</button><button class="ops-button primary" type="submit">发布</button></div>
      </form>
    </div>

    <div v-if="movieOpen" class="ops-modal-backdrop" @click.self="movieOpen = false">
      <form class="ops-modal ops-modal-wide" @submit.prevent="saveMovie">
        <div class="ops-modal-head"><div><span class="ops-overline">{{ movieForm.id ? 'EDIT MOVIE' : 'NEW MOVIE' }}</span><h2>{{ movieForm.id ? '编辑影片' : '新增影片' }}</h2></div><button type="button" class="ops-icon-button" @click="movieOpen = false"><X :size="18" /></button></div>
        <div class="ops-form-grid">
          <label class="ops-field"><span>片名</span><input v-model="movieForm.title" required maxlength="120" /></label>
          <label class="ops-field"><span>外文片名</span><input v-model="movieForm.originalTitle" required maxlength="160" /></label>
          <label class="ops-field"><span>时长（分钟）</span><input v-model.number="movieForm.durationMinutes" type="number" min="1" max="500" required /></label>
          <label class="ops-field"><span>上映日期</span><input v-model="movieForm.releaseDate" type="date" /></label>
          <label class="ops-field"><span>导演</span><input v-model="movieForm.director" placeholder="例如：丹尼斯·维伦纽瓦" /></label>
          <label class="ops-field"><span>主演</span><input v-model="movieForm.cast" placeholder="多人用顿号分隔" /></label>
          <label class="ops-field"><span>类型标签</span><input v-model="movieForm.genre" placeholder="科幻、冒险" /></label>
          <div class="ops-field wide movie-media-editor">
            <span>海报图片</span>
            <div class="movie-media-row">
              <div class="movie-media-preview poster">
                <img v-if="movieForm.posterUrl" :src="movieForm.posterUrl" alt="海报预览" />
                <ImagePlus v-else :size="23" />
              </div>
              <div class="movie-media-actions">
                <button type="button" class="ops-button ghost" :disabled="posterUploading" @click="chooseImage('poster')">
                  <LoaderCircle v-if="posterUploading" class="spin" :size="15" />
                  <ImagePlus v-else :size="15" />
                  {{ posterUploading ? '上传中' : '从本地选择海报' }}
                </button>
                <small>JPG、PNG 或 WebP，最大 8 MB</small>
                <input ref="posterInput" type="file" accept="image/jpeg,image/png,image/webp" hidden @change="uploadImage($event, 'poster')" />
              </div>
            </div>
          </div>
          <div class="ops-field wide movie-media-editor">
            <span>背景图</span>
            <div class="movie-media-row backdrop">
              <div class="movie-media-preview backdrop">
                <img v-if="movieForm.backdropUrl" :src="movieForm.backdropUrl" alt="背景图预览" />
                <ImagePlus v-else :size="23" />
              </div>
              <div class="movie-media-actions">
                <button type="button" class="ops-button ghost" :disabled="backdropUploading" @click="chooseImage('backdrop')">
                  <LoaderCircle v-if="backdropUploading" class="spin" :size="15" />
                  <ImagePlus v-else :size="15" />
                  {{ backdropUploading ? '上传中' : '从本地选择背景图' }}
                </button>
                <small>详情页顶部会使用这张图</small>
                <input ref="backdropInput" type="file" accept="image/jpeg,image/png,image/webp" hidden @change="uploadImage($event, 'backdrop')" />
              </div>
            </div>
          </div>
          <label class="ops-field wide"><span>简介</span><textarea v-model="movieForm.synopsis" required maxlength="2000" rows="4"></textarea></label>
        </div>
        <p class="ops-modal-note">下架影片只影响新排片入口，不删除历史场次和已售订单。影片资料保存后，用户端详情与海报标签会同步更新。</p>
        <div class="ops-modal-actions"><button type="button" class="ops-button ghost" @click="movieOpen = false">取消</button><button class="ops-button primary" type="submit">保存影片</button></div>
      </form>
    </div>

    <div v-if="hallOpen" class="ops-modal-backdrop" @click.self="hallOpen = false">
      <form class="ops-modal" @submit.prevent="saveHall">
        <div class="ops-modal-head"><div><span class="ops-overline">{{ hallForm.id ? 'EDIT HALL' : 'NEW HALL' }}</span><h2>{{ hallForm.id ? '编辑影厅' : '新增影厅' }}</h2></div><button type="button" class="ops-icon-button" @click="hallOpen = false"><X :size="18" /></button></div>
        <div class="ops-form-grid">
          <label class="ops-field wide"><span>影厅名称</span><input v-model="hallForm.name" required maxlength="60" placeholder="例如：3 号厅" /></label>
          <label class="ops-field"><span>座位行数</span><input v-model.number="hallForm.seatRows" type="number" min="1" max="30" /></label>
          <label class="ops-field"><span>座位列数</span><input v-model.number="hallForm.seatColumns" type="number" min="1" max="40" /></label>
          <label class="ops-field wide"><span>银幕制式</span><select v-model="hallForm.screenType"><option value="STANDARD">STANDARD</option><option value="IMAX">IMAX</option><option value="DOLBY">DOLBY</option></select></label>
        </div>
        <p class="ops-modal-note">座位模板会自动生成行列编号，前两排作为优选座位。已存在未开场场次时不能调整座位规模。</p>
        <div class="ops-modal-actions"><button type="button" class="ops-button ghost" @click="hallOpen = false">取消</button><button class="ops-button primary" type="submit">保存影厅</button></div>
      </form>
    </div>

    <div v-if="orderLoading" class="ops-modal-backdrop">
      <div class="ops-modal ops-order-loading"><LoaderCircle class="spin" :size="23" /></div>
    </div>

    <div v-if="seatMapOpen" class="ops-modal-backdrop" @click.self="seatMapOpen = false">
      <section class="ops-modal screening-seat-modal">
        <div class="ops-modal-head">
          <div>
            <span class="ops-overline">SCREENING SEATS</span>
            <h2>{{ seatMapData ? `${seatMapData.movieTitle} · 座位图` : '场次座位图' }}</h2>
          </div>
          <button type="button" class="ops-icon-button" aria-label="关闭" @click="seatMapOpen = false">
            <X :size="18" />
          </button>
        </div>
        <div v-if="seatMapLoading" class="ops-empty">
          <LoaderCircle class="spin" :size="22" />
        </div>
        <template v-else-if="seatMapData">
          <div class="screening-seat-summary">
            <span>{{ seatMapData.startsAt ? fullDateTime(seatMapData.startsAt) : '' }}</span>
            <span>可售 {{ seatMapData.seats.filter((seat) => seat.status === 'AVAILABLE').length }}</span>
            <span>锁定 {{ seatMapData.seats.filter((seat) => seat.status === 'HELD').length }}</span>
            <span>已售 {{ seatMapData.seats.filter((seat) => seat.status === 'SOLD').length }}</span>
          </div>
          <div class="screening-seat-legend">
            <span><i class="seat-state available"></i>可售</span>
            <span><i class="seat-state held"></i>锁定</span>
            <span><i class="seat-state sold"></i>已售</span>
            <span><i class="seat-state disabled"></i>停用</span>
          </div>
          <div class="screening-seat-scroll">
            <div
              class="screening-seat-grid"
              :style="{ '--ops-seat-cols': Math.max(...seatMapData.seats.map((seat) => seat.column), 1) }"
            >
              <i
                v-for="seat in seatMapData.seats"
                :key="seat.id"
                class="ops-seat-cell"
                :class="seat.status.toLowerCase()"
                :style="{ gridColumn: seat.column, gridRow: seat.row }"
                :title="`${seat.label} · ${money(seat.price)} · ${seat.status}`"
              ></i>
            </div>
          </div>
        </template>
      </section>
    </div>

    <div v-if="reviewModalOpen" class="ops-modal-backdrop" @click.self="reviewModalOpen = false">
      <section class="ops-modal">
        <div class="ops-modal-head">
          <div><span class="ops-overline">MOVIE REVIEWS</span><h2>{{ reviewModalTitle }} · 影评</h2></div>
          <button type="button" class="ops-icon-button" aria-label="关闭" @click="reviewModalOpen = false"><X :size="18" /></button>
        </div>
        <div v-if="!adminReviews.length" class="ops-empty">暂无该影片的点评</div>
        <div v-else class="review-manage-list review-modal-list">
          <article v-for="review in adminReviews" :key="review.id" :class="{ hidden: review.status === 'HIDDEN' }">
            <div class="review-manage-head">
              <div><strong>{{ review.movieTitle }}</strong><span><Star :size="12" fill="currentColor" /> {{ review.rating }} 星</span></div>
              <span>{{ fullDateTime(review.createdAt) }}</span>
            </div>
            <p>{{ review.content }}</p>
            <div class="review-manage-foot">
              <i class="ops-status" :data-status="review.status">{{ review.status === 'ACTIVE' ? '公开中' : '已隐藏' }}</i>
              <button class="ops-button ghost" @click="toggleReview(review)">{{ review.status === 'ACTIVE' ? '隐藏点评' : '恢复展示' }}</button>
            </div>
          </article>
        </div>
      </section>
    </div>

    <div v-if="selectedOrder" class="ops-modal-backdrop" @click.self="selectedOrder = null">
      <section class="ops-modal order-detail-modal">
        <div class="ops-modal-head">
          <div>
            <span class="ops-overline">ORDER DETAIL</span>
            <h2>订单详情</h2>
          </div>
          <button type="button" class="ops-icon-button" aria-label="关闭" @click="selectedOrder = null">
            <X :size="18" />
          </button>
        </div>
        <div class="order-detail-grid">
          <div><span>订单号</span><strong>{{ selectedOrder.orderNo }}</strong></div>
          <div><span>状态</span><i class="ops-status" :data-status="selectedOrder.status">{{ statusLabel[selectedOrder.status] || selectedOrder.status }}</i></div>
          <div><span>影片</span><strong>{{ selectedOrder.movieTitle || '--' }}</strong></div>
          <div><span>场次</span><strong>{{ selectedOrder.startsAt ? fullDateTime(selectedOrder.startsAt) : '--' }}</strong></div>
          <div><span>座位</span><strong>{{ selectedOrder.seats.join('、') || '--' }}</strong></div>
          <div><span>联系人</span><strong>{{ selectedOrder.contactName }} · {{ selectedOrder.contactPhone }}</strong></div>
          <div><span>下单时间</span><strong>{{ selectedOrder.createdAt ? fullDateTime(selectedOrder.createdAt) : '--' }}</strong></div>
          <div><span>支付时间</span><strong>{{ selectedOrder.paidAt ? fullDateTime(selectedOrder.paidAt) : '--' }}</strong></div>
          <div><span>原价</span><strong>{{ money(selectedOrder.originalAmount) }}</strong></div>
          <div><span>优惠</span><strong>{{ money(selectedOrder.discountAmount) }}</strong></div>
          <div class="order-detail-total"><span>实付</span><strong>{{ money(selectedOrder.totalAmount) }}</strong></div>
        </div>
        <div class="ops-modal-actions">
          <button type="button" class="ops-button ghost" @click="selectedOrder = null">关闭</button>
          <button
            v-if="selectedOrder.status === 'TICKET_ISSUED'"
            type="button"
            class="ops-button primary"
            :disabled="Boolean(orderCheckinLoading)"
            @click="checkinPendingOrder(selectedOrder)"
          >
            <LoaderCircle v-if="orderCheckinLoading" class="spin" :size="15" />
            <ScanLine v-else :size="15" />
            核销本单全部票券
          </button>
        </div>
      </section>
    </div>
  </div>
</template>
