<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ChevronRight, MapPin, Search, SlidersHorizontal, TicketCheck } from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, Movie, Screening } from '../api/types'
import { localDate, money, time } from '../lib/format'

const router = useRouter()
const cinemas = ref<Cinema[]>([])
const movies = ref<Movie[]>([])
const screenings = ref<Screening[]>([])
const activeCinema = ref<number | null>(null)
const query = ref('')
const loading = ref(true)
const error = ref('')
const activeDate = ref(localDate(new Date()))
const activeFilter = ref('')
const allScreenings = ref<Screening[]>([])
const loadingDay = ref(false)

const today = new Date()
const dates = Array.from({ length: 4 }, (_, index) => {
  const date = new Date(today)
  date.setDate(today.getDate() + index)
  return {
    value: localDate(date),
    label: index === 0 ? '今天' : index === 1 ? '明天' : `${date.getMonth() + 1}/${date.getDate()}`,
    weekday: ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][date.getDay()],
  }
})

const filtered = computed(() => {
  const keyword = query.value.trim()
  return cinemas.value.filter((cinema) => {
    const matchesKeyword =
      !keyword || cinema.name.includes(keyword) || cinema.address.includes(keyword)
    const items = allScreenings.value.filter((item) => item.cinemaId === cinema.id)
    const matchesFilter =
      !activeFilter.value
      || (activeFilter.value === 'showing' && items.length > 0)
      || (activeFilter.value === 'imax' && items.some((item) => item.format === 'IMAX'))
      || (activeFilter.value === 'evening' && items.some((item) => item.startsAt.slice(11, 13) >= '18'))
    return matchesKeyword && matchesFilter
  })
})
const selected = computed(() =>
  filtered.value.find((cinema) => cinema.id === activeCinema.value) ?? filtered.value[0] ?? null,
)
const selectedScreenings = computed(() =>
  [...screenings.value]
    .filter((item) => item.cinemaId === selected.value?.id)
    .sort((a, b) => a.startsAt.localeCompare(b.startsAt)),
)
const movieOf = (id: number) => movies.value.find((movie) => movie.id === id)
const priceOf = (cinemaId: number) => {
  const prices = allScreenings.value
    .filter((item) => item.cinemaId === cinemaId)
    .map((item) => item.basePrice)
  return prices.length ? Math.min(...prices) : null
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [cinemaList, movieList] = await Promise.all([api.cinemas(), api.movies()])
    cinemas.value = cinemaList
    movies.value = movieList
    activeCinema.value = cinemaList[0]?.id ?? null
    allScreenings.value = await api.screenings({ date: activeDate.value }).catch(() => [])
    await loadScreenings()
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function loadScreenings() {
  if (!selected.value) return
  loadingDay.value = true
  try {
    const dayScreenings = await api.screenings({ date: activeDate.value })
    allScreenings.value = dayScreenings
    const cinemaScreenings = dayScreenings.filter(
      (item) => item.cinemaId === selected.value?.id,
    )
    screenings.value = cinemaScreenings
  } catch {
    screenings.value = []
    allScreenings.value = []
  } finally {
    loadingDay.value = false
  }
}

async function chooseCinema(cinema: Cinema) {
  activeCinema.value = cinema.id
  screenings.value = allScreenings.value.filter((item) => item.cinemaId === cinema.id)
}

function chooseFilter(keyword: string) {
  activeFilter.value = activeFilter.value === keyword ? '' : keyword
  query.value = ''
  if (activeFilter.value && filtered.value[0]) {
    chooseCinema(filtered.value[0])
  }
}

function changeDate(value: string) {
  activeDate.value = value
  loadScreenings()
}

onMounted(load)
</script>

<template>
  <div class="cinema-page">
    <div class="cinema-toolbar">
      <button class="mini-city"><MapPin :size="14" /> 上海 <ChevronRight :size="13" /></button>
      <div class="cinema-filter-links">
        <button :class="{ active: !activeFilter }" @click="chooseFilter('')">全部</button>
        <button :class="{ active: activeFilter === 'showing' }" @click="chooseFilter('showing')">今日有场</button>
        <button :class="{ active: activeFilter === 'imax' }" @click="chooseFilter('imax')">IMAX</button>
        <button :class="{ active: activeFilter === 'evening' }" @click="chooseFilter('evening')">晚间场</button>
      </div>
      <span class="cinema-sort"><SlidersHorizontal :size="14" /> 默认排序</span>
    </div>

    <label class="cinema-search mini-search">
      <Search :size="17" />
      <input v-model="query" placeholder="搜索影院名称或地址" @input="activeFilter = ''" />
    </label>

    <div v-if="error" class="mini-error">{{ error }}</div>
    <div v-else-if="loading" class="mini-loading">正在读取影院...</div>
    <template v-else>
      <div v-if="!filtered.length" class="mini-empty">
        <span>没有找到匹配的影院</span>
      </div>
      <div v-else class="cinema-picker">
        <button
          v-for="cinema in filtered"
          :key="cinema.id"
          class="cinema-pick-card"
          :class="{ active: selected?.id === cinema.id }"
          @click="chooseCinema(cinema)"
        >
          <div>
            <strong>{{ cinema.name.replace('幕间影城 · ', '') }}</strong>
            <span>{{ cinema.address }}</span>
            <div class="cinema-tags">
              <span v-if="allScreenings.some((item) => item.cinemaId === cinema.id && item.format === 'IMAX')">IMAX</span>
              <span v-if="allScreenings.some((item) => item.cinemaId === cinema.id)">
                {{ allScreenings.filter((item) => item.cinemaId === cinema.id).length }} 场
              </span>
              <span v-else>当日无场</span>
            </div>
          </div>
          <div class="cinema-card-side">
            <span v-if="priceOf(cinema.id)" class="cinema-price">
              {{ money(priceOf(cinema.id)!) }}<small>起</small>
            </span>
            <span class="cinema-card-action">选场次 <ChevronRight :size="13" /></span>
          </div>
        </button>
      </div>

      <section v-if="selected && filtered.includes(selected)" class="cinema-showtimes">
        <div class="mini-section-title">
          <div>
            <span class="mini-eyebrow">TODAY'S SHOWTIMES</span>
            <h2>{{ selected.name }}</h2>
          </div>
          <TicketCheck :size="20" />
        </div>
        <div class="mini-date-row">
          <button
            v-for="day in dates"
            :key="day.value"
            :class="{ active: activeDate === day.value }"
            :disabled="loadingDay"
            @click="changeDate(day.value)"
          >
            <span>{{ day.label }}</span>
            <small>{{ day.weekday }}</small>
          </button>
        </div>
        <div v-if="loadingDay" class="mini-loading">正在读取当日场次...</div>
        <div v-else-if="!selectedScreenings.length" class="mini-empty cinema-empty">
          <span>这一天暂无场次</span>
          <small>可以切换日期，或继续浏览其他影院。</small>
        </div>
        <div v-else class="compact-showtimes">
          <button
            v-for="item in selectedScreenings"
            :key="item.id"
            class="compact-showtime"
            @click="router.push(`/booking/${item.id}`)"
          >
            <div class="showtime-time">
              <strong>{{ time(item.startsAt) }}</strong>
              <span>{{ item.format }} · {{ item.language }}</span>
            </div>
            <div class="showtime-movie">
              <strong>{{ movieOf(item.movieId)?.title || '影片' }}</strong>
              <span>{{ movieOf(item.movieId)?.genres?.[0] || '正在热映' }} · {{ movieOf(item.movieId)?.durationMinutes }} 分钟</span>
            </div>
            <div class="showtime-buy">
              <strong>{{ money(item.basePrice) }}<small>起</small></strong>
              <span>购票</span>
            </div>
          </button>
        </div>
      </section>
    </template>
  </div>
</template>
