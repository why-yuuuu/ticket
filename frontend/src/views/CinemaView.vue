<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { MapPin, Search, TicketCheck } from 'lucide-vue-next'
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
  return cinemas.value.filter((cinema) =>
    !keyword || cinema.name.includes(keyword) || cinema.address.includes(keyword),
  )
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

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [cinemaList, movieList] = await Promise.all([api.cinemas(), api.movies()])
    cinemas.value = cinemaList
    movies.value = movieList
    activeCinema.value = cinemaList[0]?.id ?? null
    await loadScreenings()
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function loadScreenings() {
  if (!selected.value) return
  try {
    screenings.value = await api.screenings({
      cinemaId: selected.value.id,
      date: activeDate.value,
    })
  } catch {
    screenings.value = []
  }
}

async function chooseCinema(cinema: Cinema) {
  activeCinema.value = cinema.id
  await loadScreenings()
}

function chooseFilter(keyword: string) {
  activeFilter.value = keyword
  query.value = keyword
}

onMounted(load)
</script>

<template>
  <div class="cinema-page">
    <header class="mini-page-head">
      <div>
        <span class="mini-eyebrow">SHANGHAI · CINEMAS</span>
        <h1>选影院</h1>
      </div>
      <span class="mini-city"><MapPin :size="14" /> 上海</span>
    </header>

    <div class="mini-filter-row">
      <span>上海全城</span>
      <button :class="{ active: !activeFilter }" @click="chooseFilter('')">全部影院</button>
      <button :class="{ active: activeFilter === '静安' }" @click="chooseFilter('静安')">静安店</button>
      <button :class="{ active: activeFilter === '徐汇' }" @click="chooseFilter('徐汇')">徐汇店</button>
      <button :class="{ active: activeFilter === '陆家嘴' }" @click="chooseFilter('陆家嘴')">陆家嘴店</button>
    </div>

    <label class="mini-search">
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
              <span>可退改</span>
              <span>观影小食</span>
              <span>可停车</span>
            </div>
          </div>
          <span class="cinema-tag">¥ 19.9 起</span>
        </button>
      </div>

      <section v-if="selected && filtered.includes(selected)" class="cinema-showtimes">
        <div class="mini-section-title">
          <div>
            <span class="mini-eyebrow">SHOWTIMES</span>
            <h2>{{ selected.name }}</h2>
          </div>
          <TicketCheck :size="20" />
        </div>
        <div class="mini-date-row">
          <button
            v-for="day in dates"
            :key="day.value"
            :class="{ active: activeDate === day.value }"
            @click="activeDate = day.value; loadScreenings()"
          >
            <span>{{ day.label }}</span>
            <small>{{ day.weekday }}</small>
          </button>
        </div>
        <div v-if="!selectedScreenings.length" class="mini-empty cinema-empty">
          <span>当前日期暂无场次</span>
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
              <span>{{ movieOf(item.movieId)?.rating ? `${movieOf(item.movieId)?.rating} 分` : '暂无评分' }}</span>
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
