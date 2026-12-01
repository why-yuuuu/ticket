<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ChevronRight, MapPin, Search, SlidersHorizontal, TicketCheck } from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, Movie, Screening } from '../api/types'
import { localDate, money, time } from '../lib/format'
import type { LocationSelection } from '../lib/regions'
import { useLocationStore } from '../stores/location'
import LocationPicker from '../components/LocationPicker.vue'

const router = useRouter()
const route = useRoute()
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
const sort = ref<'default' | 'price' | 'name'>('default')
const sortOpen = ref(false)
const location = useLocationStore()
const locationOpen = ref(false)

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
  const result = cinemas.value.filter((cinema) => {
    const matchesKeyword =
      !keyword || cinema.name.includes(keyword) || cinema.address.includes(keyword)
    const items = allScreenings.value.filter((item) => item.cinemaId === cinema.id)
    const matchesFilter =
      !activeFilter.value
      || (activeFilter.value === 'showing' && items.length > 0)
      || (activeFilter.value === 'imax' && items.some((item) => item.format === 'IMAX'))
      || (activeFilter.value === 'evening' && items.some((item) => item.startsAt.slice(11, 13) >= '18'))
    const matchesDistrict =
      !location.selection.districtName
      || cinema.address.includes(location.selection.districtName)
    return matchesKeyword && matchesFilter && matchesDistrict
  })
  if (sort.value === 'price') {
    result.sort((a, b) => (priceOf(a.id) ?? Infinity) - (priceOf(b.id) ?? Infinity))
  } else if (sort.value === 'name') {
    result.sort((a, b) => a.name.localeCompare(b.name, 'zh-CN'))
  }
  return result
})
const selected = computed(() =>
  filtered.value.find((cinema) => cinema.id === activeCinema.value)
    ?? filtered.value.find((cinema) => String(cinema.id) === route.query.cinemaId)
    ?? filtered.value[0]
    ?? null,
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
    const [cinemaList, movieList] = await Promise.all([
      api.cinemas(location.selection.cityCode),
      api.movies(),
    ])
    cinemas.value = cinemaList
    movies.value = movieList
    const requestedCinema = Number(route.query.cinemaId)
    activeCinema.value = cinemaList.find((cinema) => cinema.id === requestedCinema)?.id
      ?? cinemaList[0]?.id
      ?? null
    allScreenings.value = await api.screenings({ date: activeDate.value }).catch(() => [])
    await loadScreenings()
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function loadCinemas() {
  loading.value = true
  error.value = ''
  sortOpen.value = false
  try {
    cinemas.value = await api.cinemas(location.selection.cityCode)
    activeCinema.value = cinemas.value[0]?.id ?? null
    screenings.value = []
    await loadScreenings()
  } catch (err) {
    cinemas.value = []
    screenings.value = []
    allScreenings.value = []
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
  await router.replace({ query: { ...route.query, cinemaId: cinema.id } })
  await nextTick()
  document.querySelector('.cinema-showtimes')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function chooseLocation(selection: LocationSelection) {
  location.setLocation(selection)
  locationOpen.value = false
}

function chooseSort(value: 'default' | 'price' | 'name') {
  sort.value = value
  sortOpen.value = false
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

watch(
  () => location.selection.cityCode,
  loadCinemas,
)

onMounted(load)
</script>

<template>
  <div class="cinema-page">
    <div class="cinema-toolbar">
      <button
        class="mini-city"
        aria-label="选择城市和区域"
        :aria-expanded="locationOpen"
        @click="locationOpen = true"
      >
        <MapPin :size="14" />
        <span>{{ location.selection.cityName.replace(/市$/, '') }}</span>
        <small>{{ location.districtLabel }}</small>
        <ChevronRight :size="13" />
      </button>
      <div class="cinema-filter-links">
        <button :class="{ active: !activeFilter }" @click="chooseFilter('')">全部</button>
        <button :class="{ active: activeFilter === 'showing' }" @click="chooseFilter('showing')">今日有场</button>
        <button :class="{ active: activeFilter === 'imax' }" @click="chooseFilter('imax')">IMAX</button>
        <button :class="{ active: activeFilter === 'evening' }" @click="chooseFilter('evening')">晚间场</button>
      </div>
      <div class="cinema-sort-wrap">
        <button class="cinema-sort" :aria-expanded="sortOpen" @click="sortOpen = !sortOpen">
          <SlidersHorizontal :size="14" />
          {{ sort === 'default' ? '默认排序' : sort === 'price' ? '价格最低' : '影院名称' }}
        </button>
        <div v-if="sortOpen" class="cinema-sort-menu">
          <button v-for="item in [
            { value: 'default' as const, label: '默认排序' },
            { value: 'price' as const, label: '价格从低到高' },
            { value: 'name' as const, label: '影院名称' },
          ]" :key="item.value" :class="{ active: sort === item.value }" @click="chooseSort(item.value)">
            {{ item.label }}
          </button>
        </div>
      </div>
    </div>

    <label class="cinema-search mini-search">
      <Search :size="17" />
      <input v-model="query" placeholder="搜索影院名称或地址" @input="activeFilter = ''" />
    </label>

    <div v-if="error" class="mini-error">{{ error }}</div>
    <div v-else-if="loading" class="mini-loading">正在读取影院...</div>
    <template v-else>
      <div v-if="!filtered.length" class="mini-empty">
        <span>
          {{ location.selection.districtName
            ? '这个区域没有匹配的影院'
            : `${location.selection.cityName}暂无影院` }}
        </span>
        <small v-if="!location.selection.districtName">试试其他城市，或切换回上海。</small>
      </div>
      <div v-else class="cinema-picker">
        <div
          v-for="cinema in filtered"
          :key="cinema.id"
          class="cinema-pick-card"
          :class="{ active: selected?.id === cinema.id }"
          role="button"
          tabindex="0"
          @click="chooseCinema(cinema)"
          @keydown.enter="chooseCinema(cinema)"
          @keydown.space.prevent="chooseCinema(cinema)"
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
        </div>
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
    <LocationPicker
      :open="locationOpen"
      :selection="location.selection"
      @close="locationOpen = false"
      @select="chooseLocation"
    />
  </div>
</template>
