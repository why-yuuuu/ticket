<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  Banknote,
  CalendarDays,
  CheckCircle2,
  KeyRound,
  LoaderCircle,
  MapPin,
  Percent,
  ScanLine,
  TicketCheck,
  UsersRound,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { AdminOrder, Cinema, CouponTemplate, Dashboard } from '../api/types'
import { localDate, money } from '../lib/format'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'

const auth = useAuthStore()
const ui = useUiStore()
const cinemas = ref<Cinema[]>([])
const selectedCinema = ref<number | null>(null)
const tomorrow = new Date()
tomorrow.setDate(tomorrow.getDate() + 1)
const selectedDate = ref(localDate(tomorrow))
const dashboard = ref<Dashboard | null>(null)
const orders = ref<AdminOrder[]>([])
const loading = ref(true)
const dataLoading = ref(false)
const error = ref('')
const pickupCode = ref('')
const checkinLoading = ref(false)
const checkinResult = ref('')
const checkinError = ref('')
const couponTemplates = ref<CouponTemplate[]>([])
const couponError = ref('')
const couponSaving = ref(false)
const couponForm = reactive({
  name: '',
  discountAmount: 12,
  minSpend: 58,
  totalStock: 100,
  days: 14,
})

const canCheckin = computed(() => auth.user?.roles.includes('CINEMA_ADMIN') ?? false)

async function loadCinemas() {
  if (!auth.isLoggedIn) {
    loading.value = false
    return
  }
  try {
    cinemas.value = await api.myCinemas()
    selectedCinema.value = cinemas.value[0]?.id ?? null
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function loadDashboard() {
  if (!selectedCinema.value) return
  dataLoading.value = true
  error.value = ''
  try {
    const [stats, orderList, couponList] = await Promise.all([
      api.dashboard(selectedCinema.value, selectedDate.value),
      api.adminOrders(selectedCinema.value, selectedDate.value),
      api.adminCoupons(selectedCinema.value),
    ])
    dashboard.value = stats
    orders.value = orderList
    couponTemplates.value = couponList
  } catch (err) {
    error.value = apiError(err)
  } finally {
    dataLoading.value = false
  }
}

async function createCoupon() {
  if (!selectedCinema.value) return
  if (!couponForm.name.trim() || couponForm.discountAmount <= 0 || couponForm.totalStock <= 0) {
    couponError.value = '请填写券名称、优惠金额和库存'
    return
  }
  const starts = new Date()
  const ends = new Date(starts)
  ends.setDate(ends.getDate() + couponForm.days)
  couponSaving.value = true
  couponError.value = ''
  try {
    await api.createCoupon(selectedCinema.value, {
      name: couponForm.name.trim(),
      discountAmount: Math.round(couponForm.discountAmount * 100),
      minSpend: Math.round(couponForm.minSpend * 100),
      totalStock: couponForm.totalStock,
      startsAt: isoLocal(starts),
      endsAt: isoLocal(ends),
    })
    couponForm.name = ''
    ui.toast('优惠券已发布', 'success')
    couponTemplates.value = await api.adminCoupons(selectedCinema.value)
  } catch (err) {
    couponError.value = apiError(err)
  } finally {
    couponSaving.value = false
  }
}

function isoLocal(value: Date) {
  const pad = (part: number) => String(part).padStart(2, '0')
  return (
    `${value.getFullYear()}-${pad(value.getMonth() + 1)}-${pad(value.getDate())}` +
    `T${pad(value.getHours())}:${pad(value.getMinutes())}:${pad(value.getSeconds())}`
  )
}

async function checkin() {
  if (!pickupCode.value.trim() || !selectedCinema.value) return
  checkinLoading.value = true
  checkinError.value = ''
  checkinResult.value = ''
  try {
    const result = await api.checkin(pickupCode.value.trim(), selectedCinema.value)
    checkinResult.value = result.ticketNo
    pickupCode.value = ''
    ui.toast('核销成功，票券已标记为已使用', 'success')
    await loadDashboard()
  } catch (err) {
    checkinError.value = apiError(err)
  } finally {
    checkinLoading.value = false
  }
}

onMounted(loadCinemas)
watch([selectedCinema, selectedDate], loadDashboard)
</script>

<template>
  <div class="ops-view page page-top">
    <section v-if="!auth.isLoggedIn" class="account-guest">
      <span class="account-guest-icon"><KeyRound :size="28" /></span>
      <h1>请先登录运营账号</h1>
      <p>影院运营账号可以查看授权影院、订单并完成取票核销。</p>
      <button class="btn btn-primary" @click="ui.openLogin()">登录工作台</button>
    </section>
    <div v-else-if="loading" class="page-loading">
      <LoaderCircle class="spin" :size="24" />
    </div>
    <section v-else-if="!loading && !cinemas.length" class="account-guest">
      <span class="account-guest-icon"><KeyRound :size="28" /></span>
      <h1>当前账号没有影院权限</h1>
      <p>请使用影院运营演示账号，或为账号分配影院范围。</p>
    </section>
    <template v-else>
      <header class="ops-head">
        <div>
          <span class="section-kicker">CINEMA OPERATIONS</span>
          <h1>影院工作台</h1>
          <p>只看你被授权的影院数据。每一次核销都有服务端范围校验。</p>
        </div>
        <div class="ops-controls">
          <label class="select-field">
            <MapPin :size="15" />
            <select v-model="selectedCinema">
              <option v-for="cinema in cinemas" :key="cinema.id" :value="cinema.id">
                {{ cinema.name }}
              </option>
            </select>
          </label>
          <label class="select-field">
            <CalendarDays :size="15" />
            <input v-model="selectedDate" type="date" />
          </label>
        </div>
      </header>

      <div class="stat-grid">
        <div class="stat-card">
          <span class="stat-icon orange"><TicketCheck :size="19" /></span>
          <div>
            <span>今日场次</span>
            <strong>{{ dashboard?.screeningCount ?? 0 }}</strong>
          </div>
        </div>
        <div class="stat-card">
          <span class="stat-icon ink"><UsersRound :size="19" /></span>
          <div>
            <span>售出座位</span>
            <strong>{{ dashboard?.soldSeatCount ?? 0 }}</strong>
          </div>
        </div>
        <div class="stat-card">
          <span class="stat-icon green"><Banknote :size="19" /></span>
          <div>
            <span>票房收入</span>
            <strong>{{ money(dashboard?.revenueAmount) }}</strong>
          </div>
        </div>
      </div>

      <div v-if="error" class="error-banner">{{ error }}</div>

      <div class="ops-grid">
        <section class="ops-panel orders-panel">
          <div class="panel-head">
            <div>
              <h2>当日订单</h2>
              <p>{{ orders.length }} 笔订单</p>
            </div>
            <LoaderCircle v-if="dataLoading" class="spin" :size="18" />
          </div>
          <div v-if="!orders.length && !dataLoading" class="ops-empty">
            这一天还没有订单
          </div>
          <div v-else class="ops-order-list">
            <div v-for="order in orders" :key="order.orderNo" class="ops-order-row">
              <div>
                <strong>{{ order.orderNo.slice(-8) }}</strong>
                <span>{{ order.contactName }} · {{ order.seats.join('、') }}</span>
              </div>
              <span class="ops-order-amount">
                {{ money(order.totalAmount) }}
                <small v-if="order.discountAmount">券减 {{ money(order.discountAmount) }}</small>
              </span>
              <span class="mini-status">{{ order.status }}</span>
            </div>
          </div>
        </section>

        <section class="ops-panel checkin-panel">
          <div class="panel-head">
            <div>
              <h2>取票核销</h2>
              <p>输入观众票夹中的 8 位取票码</p>
            </div>
            <ScanLine :size="21" />
          </div>
          <form class="checkin-form" @submit.prevent="checkin">
            <label class="checkin-input">
              <span>取票码</span>
              <input
                v-model="pickupCode"
                inputmode="numeric"
                maxlength="8"
                placeholder="例如 74185296"
                :disabled="!canCheckin"
              />
            </label>
            <button
              class="btn btn-primary btn-block"
              :disabled="checkinLoading || !pickupCode || !canCheckin"
              type="submit"
            >
              <LoaderCircle v-if="checkinLoading" class="spin" :size="17" />
              <ScanLine v-else :size="17" />
              {{ checkinLoading ? '正在核验' : '确认核销' }}
            </button>
          </form>
          <div v-if="checkinResult" class="checkin-success">
            <CheckCircle2 :size="18" />
            <div>
              <strong>核销成功</strong>
              <span>票券 {{ checkinResult }}</span>
            </div>
          </div>
          <p v-if="checkinError" class="form-error">{{ checkinError }}</p>
          <div class="checkin-note">
            <span>重复核销会被拒绝并返回 409。</span>
            <span>影院范围不符会被拒绝并返回 403。</span>
          </div>
        </section>
      </div>

      <section class="ops-panel coupon-admin-panel">
        <div class="panel-head coupon-panel-head">
          <div>
            <span class="section-kicker">COUPON CAMPAIGNS</span>
            <h2>优惠券活动</h2>
            <p>为本影院发券；领取库存由 Redis 预占、MySQL 条件扣减共同保护。</p>
          </div>
          <Percent :size="21" />
        </div>
        <div class="coupon-admin-grid">
          <form class="coupon-form" @submit.prevent="createCoupon">
            <label class="field">
              <span>活动名称</span>
              <input v-model.trim="couponForm.name" maxlength="80" placeholder="例如：周末观影立减" />
            </label>
            <div class="coupon-form-row">
              <label class="field">
                <span>立减金额（元）</span>
                <input v-model.number="couponForm.discountAmount" inputmode="decimal" type="number" min="1" step="1" />
              </label>
              <label class="field">
                <span>使用门槛（元）</span>
                <input v-model.number="couponForm.minSpend" inputmode="decimal" type="number" min="0" step="1" />
              </label>
            </div>
            <div class="coupon-form-row">
              <label class="field">
                <span>发放库存</span>
                <input v-model.number="couponForm.totalStock" inputmode="numeric" type="number" min="1" />
              </label>
              <label class="field">
                <span>有效天数</span>
                <input v-model.number="couponForm.days" inputmode="numeric" type="number" min="1" max="90" />
              </label>
            </div>
            <p v-if="couponError" class="form-error">{{ couponError }}</p>
            <button class="btn btn-primary" :disabled="couponSaving" type="submit">
              <LoaderCircle v-if="couponSaving" class="spin" :size="16" />
              {{ couponSaving ? '发布中' : '发布优惠券' }}
            </button>
          </form>

          <div class="coupon-admin-list">
            <div v-if="!couponTemplates.length" class="ops-empty">还没有优惠券活动</div>
            <article v-for="template in couponTemplates" :key="template.id" class="admin-coupon-row">
              <div class="admin-coupon-value">{{ money(template.discountAmount) }}</div>
              <div>
                <strong>{{ template.name }}</strong>
                <span>满 {{ money(template.minSpend) }} 可用</span>
              </div>
              <div class="admin-coupon-stock">
                <strong>{{ template.remainingStock }}</strong>
                <span>/ {{ template.totalStock }} 张</span>
              </div>
            </article>
          </div>
        </div>
      </section>
    </template>
  </div>
</template>
