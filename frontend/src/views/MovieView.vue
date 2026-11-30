<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ChevronRight,
  Clock3,
  MapPin,
  Star,
  TicketCheck,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, Movie, Screening } from '../api/types'
import { dateLabel, localDate, minutes, time } from '../lib/format'

const route = useRoute()
const router = useRouter()
const movie = ref<Movie | null>(null)
const cinemas = ref<Cinema[]>([])
const screenings = ref<Screening[]>([])
const selectedCinema = ref<number | 'all'>('all')
const selectedDate = ref<string>('')
const loading = ref(true)
const scheduleLoading = ref(false)
const error = ref('')
const dates = ref<{ value: string; label: string; weekday: string }[]>([])

const today = new Date()
for (let i = 0; i < 5; i += 1) {
  const d = new Date(today)
  d.setDate(today.getDate() + i)
  const value = localDate(d)
  dates.value.push({
    value,
    label: i === 0 ? '今天' : i === 1 ? '明天' : `${d.getMonth() + 1}/${d.getDate()}`,
    weekday: ['周日', '周一', '周二', '周三', '周四', '周五', '周六'][d.getDay()],
  })
}
selectedDate.value =
  dates.value.find((day) => day.label === '明天')?.value ?? dates.value[0]?.value ?? ''

const cinemaMap = computed(() => new Map(cinemas.value.map((cinema) => [cinema.id, cinema])))
const grouped = computed(() => {
  const map = new Map<number, Screening[]>()
  for (const screening of screenings.value) {
    const list = map.get(screening.cinemaId) ?? []
    list.push(screening)
    map.set(screening.cinemaId, list)
  }
  return Array.from(map.entries()).map(([cinemaId, items]) => ({
    cinema: cinemaMap.value.get(cinemaId),
    screenings: items,
  }))
})

async function loadMovie() {
  loading.value = true
  error.value = ''
  try {
    const [detail, cinemaList] = await Promise.all([
      api.movie(String(route.params.id)),
      api.cinemas(),
    ])
    movie.value = detail
    cinemas.value = cinemaList
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function loadScreenings() {
  scheduleLoading.value = true
  try {
    screenings.value = await api.screenings({
      movieId: Number(route.params.id),
      date: selectedDate.value,
    })
  } catch (err) {
    if (!axios.isAxiosError(err) || err.response?.status !== 404) {
      error.value = apiError(err)
    }
  } finally {
    scheduleLoading.value = false
  }
}

function choose(screening: Screening) {
  router.push(`/booking/${screening.id}`)
}

onMounted(async () => {
  await loadMovie()
  await loadScreenings()
})

watch(selectedDate, loadScreenings)
</script>

<template>
  <div class="movie-view">
    <div v-if="loading" class="page movie-loading">
      <div class="detail-skeleton"></div>
    </div>
    <div v-else-if="error || !movie" class="page error-state">
      <p>{{ error || '影片不存在' }}</p>
      <RouterLink to="/" class="btn btn-primary">返回热映</RouterLink>
    </div>
    <template v-else>
      <section class="movie-detail-hero mini-movie-detail">
        <div class="movie-detail-bg">
          <img :src="movie.backdropUrl || movie.posterUrl" alt="" aria-hidden="true" />
        </div>
        <div class="page movie-detail-inner">
          <button class="btn btn-ghost btn-sm back-button" @click="router.back()">
            <ArrowLeft :size="16" />
            返回
          </button>
          <div class="movie-poster-large">
            <img :src="movie.posterUrl" :alt="movie.title" />
          </div>
          <div class="movie-detail-copy">
            <div class="eyebrow">NOW SHOWING · 热映中</div>
            <h1>{{ movie.title }}</h1>
            <p class="detail-original">{{ movie.originalTitle }}</p>
            <div class="detail-facts">
              <span class="detail-score"><Star :size="15" fill="currentColor" /> {{ movie.rating }}</span>
              <span><Clock3 :size="15" /> {{ minutes(movie.durationMinutes) }}</span>
              <span>{{ movie.releaseDate }}</span>
            </div>
            <p class="detail-synopsis">{{ movie.synopsis }}</p>
            <a href="#screenings" class="btn btn-primary">
              <TicketCheck :size="17" />
              查看场次
            </a>
            <RouterLink :to="`/reviews?movieId=${movie.id}`" class="btn btn-ghost">
              <Star :size="16" />
              观众口碑
            </RouterLink>
          </div>
        </div>
      </section>

      <section id="screenings" class="page section schedule-section mini-schedule-section">
        <div class="schedule-head">
          <div>
            <span class="section-kicker">CHOOSE A SHOW</span>
            <h2>选择场次</h2>
          </div>
          <span class="schedule-hint">场次座位实时同步</span>
        </div>

        <div class="schedule-date-row">
          <button
            v-for="day in dates"
            :key="day.value"
            class="date-tab"
            :class="{ active: selectedDate === day.value }"
            @click="selectedDate = day.value"
          >
            <strong>{{ day.label }}</strong>
            <span>{{ day.weekday }}</span>
          </button>
        </div>

        <div class="schedule-filter">
          <MapPin :size="16" />
          <button :class="{ active: selectedCinema === 'all' }" @click="selectedCinema = 'all'">
            全部影院
          </button>
          <button
            v-for="cinema in cinemas"
            :key="cinema.id"
            :class="{ active: selectedCinema === cinema.id }"
            @click="selectedCinema = cinema.id"
          >
            {{ cinema.name.replace('幕间影城 · ', '') }}
          </button>
        </div>

        <div v-if="scheduleLoading" class="schedule-loading">
          <div v-for="n in 3" :key="n" class="schedule-skeleton"></div>
        </div>
        <div v-else-if="!screenings.length" class="empty-panel">
          <TicketCheck :size="31" />
          <h3>这一天还没有可售场次</h3>
          <p>这一天已没有可售场次，换一个日期或影院试试。</p>
        </div>
        <div v-else class="cinema-schedule-list">
          <article
            v-for="group in grouped.filter((g) => selectedCinema === 'all' || g.cinema?.id === selectedCinema)"
            :key="group.cinema?.id"
            class="cinema-schedule"
          >
            <div class="cinema-schedule-info">
              <h3>{{ group.cinema?.name }}</h3>
              <p><MapPin :size="14" /> {{ group.cinema?.address }}</p>
              <span>共 {{ group.screenings.length }} 场</span>
            </div>
            <div class="showtime-grid">
              <button
                v-for="screening in group.screenings"
                :key="screening.id"
                class="showtime-button"
                @click="choose(screening)"
              >
                <strong>{{ time(screening.startsAt) }}</strong>
                <span>{{ screening.format }} · {{ screening.language }}</span>
                <span class="showtime-price">¥{{ (screening.basePrice / 100).toFixed(0) }} 起</span>
              </button>
            </div>
          </article>
        </div>

        <div class="schedule-note">
          <span>选场后请在 10 分钟内完成支付</span>
          <span>{{ dateLabel(selectedDate + 'T12:00:00') }}</span>
          <ChevronRight :size="15" />
        </div>
      </section>
    </template>
  </div>
</template>
