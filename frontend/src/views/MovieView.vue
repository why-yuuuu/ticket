<script setup lang="ts">
import axios from 'axios'
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ChevronRight,
  Heart,
  MapPin,
  MessageSquareText,
  TicketCheck,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, Movie, Screening } from '../api/types'
import { dateLabel, localDate, minutes, time } from '../lib/format'
import type { LocationSelection } from '../lib/regions'
import { useAuthStore } from '../stores/auth'
import { useLocationStore } from '../stores/location'
import { useUiStore } from '../stores/ui'
import MovieReviews from '../components/MovieReviews.vue'
import LocationPicker from '../components/LocationPicker.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const location = useLocationStore()
const ui = useUiStore()
const movie = ref<Movie | null>(null)
const cinemas = ref<Cinema[]>([])
const screenings = ref<Screening[]>([])
const selectedCinema = ref<number | 'all'>('all')
const selectedDate = ref<string>('')
const loading = ref(true)
const scheduleLoading = ref(false)
const error = ref('')
const favorite = ref(false)
const favoriteLoading = ref(false)
const locationOpen = ref(false)
const dates = ref<{ value: string; label: string; weekday: string }[]>([])
const activeTab = ref<'about' | 'reviews'>(route.query.tab === 'reviews' ? 'reviews' : 'about')
const synopsisExpanded = ref(false)
const composeTicket = computed(() =>
  typeof route.query.ticket === 'string' ? route.query.ticket : '',
)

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

const visibleCinemas = computed(() =>
  cinemas.value.filter(
    (cinema) =>
      !location.selection.districtName
      || cinema.address.includes(location.selection.districtName),
  ),
)
const visibleCinemaIds = computed(() => new Set(visibleCinemas.value.map((cinema) => cinema.id)))
const visibleScreenings = computed(() =>
  screenings.value.filter((screening) => visibleCinemaIds.value.has(screening.cinemaId)),
)
const cinemaMap = computed(() => new Map(visibleCinemas.value.map((cinema) => [cinema.id, cinema])))
const grouped = computed(() => {
  const map = new Map<number, Screening[]>()
  for (const screening of visibleScreenings.value) {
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
      api.cinemas(location.selection.cityCode),
    ])
    movie.value = detail
    cinemas.value = cinemaList
    if (auth.isLoggedIn) {
      favorite.value = (await api.favoriteState(detail.id).catch(() => ({ favorite: false }))).favorite
    }
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
}

async function toggleFavorite() {
  if (!auth.isLoggedIn) {
    ui.openLogin()
    return
  }
  if (!movie.value || favoriteLoading.value) return
  favoriteLoading.value = true
  try {
    favorite.value = favorite.value
      ? (await api.removeFavorite(movie.value.id)).favorite
      : (await api.addFavorite(movie.value.id)).favorite
    ui.toast(favorite.value ? '已加入我的收藏' : '已取消收藏', 'success')
  } catch (err) {
    ui.toast(apiError(err), 'error')
  } finally {
    favoriteLoading.value = false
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

async function loadCinemas() {
  scheduleLoading.value = true
  try {
    cinemas.value = await api.cinemas(location.selection.cityCode)
    if (
      selectedCinema.value !== 'all'
      && !cinemas.value.some((cinema) => cinema.id === selectedCinema.value)
    ) {
      selectedCinema.value = 'all'
    }
  } catch (err) {
    cinemas.value = []
    error.value = apiError(err)
  } finally {
    scheduleLoading.value = false
  }
}

function chooseLocation(selection: LocationSelection) {
  location.setLocation(selection)
  locationOpen.value = false
}

function choose(screening: Screening) {
  router.push(`/booking/${screening.id}`)
}

onMounted(async () => {
  await loadMovie()
  await loadScreenings()
})

watch(selectedDate, loadScreenings)
watch(
  () => [location.selection.cityCode, location.selection.districtName] as const,
  async () => {
    selectedCinema.value = 'all'
    await loadCinemas()
  },
)
watch(
  () => route.query.tab,
  (tab) => {
    activeTab.value = tab === 'reviews' ? 'reviews' : 'about'
  },
)

function jumpToSection() {
  document.getElementById(activeTab.value === 'reviews' ? 'reviews' : 'screenings')
    ?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function chooseTab(tab: 'about' | 'reviews') {
  activeTab.value = tab
  const query = { ...route.query, tab: tab === 'reviews' ? 'reviews' : undefined }
  if (tab === 'about') delete query.tab
  router.replace({ query })
}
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
        <div class="page mini-detail-inner">
          <header class="mini-detail-nav">
            <button aria-label="返回" @click="router.back()"><ArrowLeft :size="19" /></button>
            <strong>{{ movie.title }}</strong>
            <button
              class="mini-detail-favorite"
              :class="{ active: favorite }"
              :disabled="favoriteLoading"
              :aria-label="favorite ? '取消收藏' : '收藏影片'"
              @click="toggleFavorite"
            >
              <Heart :size="18" :fill="favorite ? 'currentColor' : 'none'" />
            </button>
          </header>
          <div class="mini-detail-card">
            <div class="mini-detail-poster">
              <img :src="movie.posterUrl" :alt="movie.title" />
            </div>
            <div class="mini-detail-copy">
              <h1>{{ movie.title }}</h1>
              <p class="detail-original">{{ movie.originalTitle }}</p>
              <div class="detail-facts">
                <span class="detail-score">{{ movie.rating || '暂无' }}</span>
                <span>{{ minutes(movie.durationMinutes) }}</span>
                <span>{{ movie.releaseDate?.slice(0, 4) }}</span>
              </div>
              <div v-if="movie.genres?.length" class="movie-genres">
                <span v-for="genre in movie.genres" :key="genre">{{ genre }}</span>
              </div>
              <div v-if="movie.director || movie.castMembers" class="movie-credits">
                <span v-if="movie.director">导演 {{ movie.director }}</span>
                <span v-if="movie.castMembers">主演 {{ movie.castMembers }}</span>
              </div>
            </div>
          </div>
          <div class="mini-detail-tabs" role="tablist" aria-label="影片信息">
            <button
              role="tab"
              :aria-selected="activeTab === 'about'"
              :class="{ active: activeTab === 'about' }"
              @click="chooseTab('about')"
            >
              简介
            </button>
            <button
              role="tab"
              :aria-selected="activeTab === 'reviews'"
              :class="{ active: activeTab === 'reviews' }"
              @click="chooseTab('reviews')"
            >
              影评
            </button>
          </div>
          <div
            v-if="activeTab === 'about'"
            class="mini-detail-synopsis"
            :class="{ collapsed: !synopsisExpanded }"
          >
            <div><strong>剧情简介</strong><span>ABOUT THE FILM</span></div>
            <p>{{ movie.synopsis }}</p>
            <button class="synopsis-toggle" @click="synopsisExpanded = !synopsisExpanded">
              {{ synopsisExpanded ? '收起' : '展开' }}
            </button>
          </div>
          <button class="mini-detail-cta" @click="jumpToSection">
            <MessageSquareText v-if="activeTab === 'reviews'" :size="17" />
            <TicketCheck v-else :size="17" />
            {{ activeTab === 'reviews' ? '查看观众影评' : '选择影院与场次' }}
            <ChevronRight :size="16" />
          </button>
        </div>
      </section>

      <section
        v-if="activeTab === 'about'"
        id="screenings"
        class="page schedule-section mini-schedule-section"
      >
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

        <div class="schedule-filter mini-schedule-filter">
          <button
            class="schedule-location"
            aria-label="选择城市和区域"
            :aria-expanded="locationOpen"
            @click="locationOpen = true"
          >
            <MapPin :size="14" />
            <span>{{ location.selection.cityName.replace(/市$/, '') }}</span>
            <small>{{ location.districtLabel }}</small>
            <ChevronRight :size="12" />
          </button>
          <button :class="{ active: selectedCinema === 'all' }" @click="selectedCinema = 'all'">
            全城
          </button>
          <button
            v-for="cinema in visibleCinemas"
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
        <div v-else-if="!cinemas.length" class="empty-panel">
          <TicketCheck :size="31" />
          <h3>{{ location.selection.cityName }}暂无影院</h3>
          <p>试试切换城市，或回到首页选择其他地点。</p>
        </div>
        <div v-else-if="!visibleCinemas.length" class="empty-panel">
          <TicketCheck :size="31" />
          <h3>{{ location.selection.districtName }}暂无影院</h3>
          <p>这个区域还没有可售影院，可以切换到全城或其他区域。</p>
        </div>
        <div v-else-if="!visibleScreenings.length" class="empty-panel">
          <TicketCheck :size="31" />
          <h3>这一天还没有可售场次</h3>
          <p>当前地点已没有可售场次，换一个日期或影院试试。</p>
        </div>
        <div v-else class="cinema-schedule-list mini-cinema-schedule-list">
          <article
            v-for="group in grouped.filter((g) => selectedCinema === 'all' || g.cinema?.id === selectedCinema)"
            :key="group.cinema?.id"
            class="cinema-schedule"
          >
            <header class="mini-schedule-cinema">
              <div><strong>{{ group.cinema?.name.replace('幕间影城 · ', '') }}</strong><span>{{ group.cinema?.address }}</span></div>
              <span>{{ group.screenings.length }} 场</span>
            </header>
            <div class="mini-showtime-list">
              <button
                v-for="screening in group.screenings"
                :key="screening.id"
                class="mini-showtime-row"
                @click="choose(screening)"
              >
                <div><strong>{{ time(screening.startsAt) }}</strong><span>{{ screening.format }} · {{ screening.language }}</span></div>
                <div class="mini-showtime-end"><span>{{ time(screening.endsAt) }} 散场</span></div>
                <div class="mini-showtime-price"><strong>¥{{ (screening.basePrice / 100).toFixed(0) }}</strong><span>起</span></div>
                <span class="mini-showtime-buy">购票</span>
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

      <section v-else id="reviews" class="page movie-detail-reviews">
        <MovieReviews
          :movie-id="movie.id"
          :movie-title="movie.title"
          :compose-ticket="composeTicket"
        />
      </section>
      <LocationPicker
        :open="locationOpen"
        :selection="location.selection"
        @close="locationOpen = false"
        @select="chooseLocation"
      />
    </template>
  </div>
</template>
