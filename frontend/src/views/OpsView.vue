<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import {
  ArrowUpRight,
  Banknote,
  CalendarDays,
  CheckCircle2,
  ChevronDown,
  CircleAlert,
  Clock3,
  Download,
  Film,
  KeyRound,
  LoaderCircle,
  MapPin,
  Plus,
  ScanLine,
  Search,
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
  AdminScreening,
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
const cinemas = ref<Cinema[]>([])
const movies = ref<Movie[]>([])
const halls = ref<AdminHall[]>([])
const screenings = ref<AdminScreening[]>([])
const orders = ref<AdminOrder[]>([])
const checkins = ref<AdminCheckin[]>([])
const coupons = ref<CouponTemplate[]>([])
const dashboard = ref<Dashboard | null>(null)
const selectedCinema = ref<number | null>(null)
const selectedDate = ref(localDate(new Date()))
const orderStatus = ref('')
const orderQuery = ref('')
const loading = ref(true)
const refreshing = ref(false)
const error = ref('')
const pickupCode = ref('')
const checkingIn = ref(false)
const checkinError = ref('')
const checkinSuccess = ref('')
const schedulerOpen = ref(false)
const couponOpen = ref(false)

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

const activeTab = computed(() => (typeof route.query.tab === 'string' ? route.query.tab : 'overview'))
const tabTitles: Record<string, [string, string]> = {
  overview: ['经营概览', '掌握今日经营状态，处理待办，快速进入核心操作。'],
  screenings: ['场次排片', '为授权影院创建场次、查看上座率和停售状态。'],
  orders: ['订单管理', '按日期、状态和联系人筛选影院订单。'],
  checkin: ['取票核销', '核销取票码，并追踪完整核销流水。'],
  campaigns: ['营销活动', '发布和查看本影院优惠券活动。'],
}
const pageTitle = computed(() => tabTitles[activeTab.value] ?? tabTitles.overview)
const pendingPickupOrders = computed(() =>
  orders.value.filter((order) => order.status === 'TICKET_ISSUED'),
)
const pendingPaymentOrders = computed(() =>
  orders.value.filter((order) => order.status === 'PENDING_PAYMENT'),
)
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
  CLOSED: '已关闭',
  ON_SALE: '售票中',
  CLOSED_SCREENING: '已停售',
}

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
    checkins.value = checkinList
    coupons.value = couponList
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

async function createScreening() {
  if (!selectedCinema.value) return
  if (!scheduler.movieId || !scheduler.hallId) {
    ui.toast('请选择影片和影厅', 'error')
    return
  }
  try {
    await api.createScreening(selectedCinema.value, {
      movieId: scheduler.movieId,
      hallId: scheduler.hallId,
      startsAt: isoLocal(scheduler.date, scheduler.time),
      basePrice: Math.round(scheduler.price * 100),
      format: scheduler.format,
      language: scheduler.language,
    })
    schedulerOpen.value = false
    selectedDate.value = scheduler.date
    await refresh()
    ui.toast('场次已创建，座位快照已生成', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  }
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
      <p>请使用影院运营演示账号，或为账号配置影院范围。</p>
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
            <select :value="selectedCinema ?? ''" @change="changeCinema">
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
            <p>请在占座有效期内完成支付</p>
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
              <div v-for="order in orders.slice(0, 6)" :key="order.orderNo" class="ops-table-row">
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
            <button class="todo-row" @click="$router.push('/ops?tab=checkin')">
              <span class="todo-icon coral"><ScanLine :size="18" /></span>
              <div><strong>{{ pendingPickupOrders.length }} 笔待核销</strong><span>已支付待入场</span></div>
              <ArrowUpRight :size="15" />
            </button>
            <button class="todo-row" @click="$router.push('/ops?tab=orders')">
              <span class="todo-icon amber"><Clock3 :size="18" /></span>
              <div><strong>{{ pendingPaymentOrders.length }} 笔待支付</strong><span>超时会自动释放座位</span></div>
              <ArrowUpRight :size="15" />
            </button>
            <div class="todo-row static">
              <span class="todo-icon blue"><Film :size="18" /></span>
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
          <button class="ops-button primary" @click="schedulerOpen = true"><Plus :size="16" /> 新增场次</button>
        </div>
        <section class="ops-card">
          <div v-if="!screenings.length" class="ops-empty">暂无场次，创建第一场排片</div>
          <div v-else class="screening-manage-list">
            <article v-for="item in screenings" :key="item.id" class="screening-manage-row">
              <div class="screening-manage-time"><strong>{{ time(item.startsAt) }}</strong><span>{{ item.format }}</span></div>
              <div class="screening-manage-main"><strong>{{ item.movieTitle }}</strong><span>{{ item.hallName }} · {{ money(item.basePrice) }} 起</span></div>
              <div class="screening-manage-capacity"><span>已售 {{ item.soldCount }} / {{ item.seatCount }}</span><div class="occupancy-bar"><span :style="{ width: `${item.occupancyRate}%` }"></span></div></div>
              <i class="ops-status" :data-status="item.status">{{ item.status === 'ON_SALE' ? '售票中' : '已停售' }}</i>
              <button v-if="item.status === 'ON_SALE'" class="ops-icon-button" title="停售" @click="closeScreening(item)"><X :size="16" /></button>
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
            <div v-for="order in orders" :key="order.orderNo" class="ops-table-row">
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

      <template v-else>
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
    </template>

    <div v-if="schedulerOpen" class="ops-modal-backdrop" @click.self="schedulerOpen = false">
      <form class="ops-modal" @submit.prevent="createScreening">
        <div class="ops-modal-head"><div><span class="ops-overline">NEW SCREENING</span><h2>新增场次</h2></div><button type="button" class="ops-icon-button" @click="schedulerOpen = false"><X :size="18" /></button></div>
        <div class="ops-form-grid">
          <label class="ops-field wide"><span>影片</span><select v-model="scheduler.movieId"><option v-for="movie in movies" :key="movie.id" :value="movie.id">{{ movie.title }} · {{ movie.durationMinutes }} 分钟</option></select></label>
          <label class="ops-field"><span>影厅</span><select v-model="scheduler.hallId"><option v-for="hall in halls" :key="hall.id" :value="hall.id">{{ hall.name }} · {{ hall.seatCount }} 座</option></select></label>
          <label class="ops-field"><span>开场日期</span><input v-model="scheduler.date" type="date" /></label>
          <label class="ops-field"><span>开场时间</span><input v-model="scheduler.time" type="time" /></label>
          <label class="ops-field"><span>票价（元）</span><input v-model.number="scheduler.price" type="number" min="1" step="1" /></label>
          <label class="ops-field"><span>制式</span><select v-model="scheduler.format"><option>2D</option><option>IMAX</option><option>3D</option></select></label>
          <label class="ops-field"><span>语言</span><select v-model="scheduler.language"><option>国语</option><option>英语</option></select></label>
        </div>
        <p class="ops-modal-note">结束时间按影片时长自动计算。影厅时间冲突会被拒绝，创建后自动生成座位快照。</p>
        <div class="ops-modal-actions"><button type="button" class="ops-button ghost" @click="schedulerOpen = false">取消</button><button class="ops-button primary" type="submit">创建场次</button></div>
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
  </div>
</template>
