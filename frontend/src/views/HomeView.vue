<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import {
  ChevronRight,
  Clapperboard,
  MapPin,
  Search,
  Star,
  TicketPercent,
  TicketCheck,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, CouponOffer, Movie } from '../api/types'
import { minutes } from '../lib/format'
import { useUiStore } from '../stores/ui'

const movies = ref<Movie[]>([])
const cinemas = ref<Cinema[]>([])
const offers = ref<CouponOffer[]>([])
const loading = ref(true)
const error = ref('')
const ui = useUiStore()
const city = ref('上海')
const district = ref('全城')
const districts = ['全城', '静安区', '徐汇区', '浦东新区', '杨浦区', '长宁区', '闵行区']

const visibleCinemas = computed(() =>
  cinemas.value.filter((cinema) =>
    district.value === '全城' || cinema.address.includes(district.value),
  ),
)

const averageRating = computed(() => {
  if (!movies.value.length) return '--'
  const rated = movies.value.filter((movie) => movie.rating)
  return (rated.reduce((sum, movie) => sum + Number(movie.rating), 0) / rated.length).toFixed(1)
})
const featured = computed(() => movies.value[0])

onMounted(async () => {
  try {
    const [movieList, cinemaList] = await Promise.all([
      api.movies(),
      api.cinemas(),
    ])
    movies.value = movieList
    cinemas.value = cinemaList
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
  offers.value = await api.couponOffers().catch(() => [])
})

function changeDistrict(event: Event) {
  district.value = (event.target as HTMLSelectElement).value
}
</script>

<template>
  <div class="home-view mini-home">
    <section class="home-top">
      <div class="home-location">
        <MapPin :size="16" />
        <select v-model="city" aria-label="选择城市"><option>上海</option></select>
        <select :value="district" aria-label="选择区域" @change="changeDistrict">
          <option v-for="item in districts" :key="item">{{ item }}</option>
        </select>
        <ChevronRight :size="14" />
      </div>
      <RouterLink :to="{ path: '/cinemas', query: { district: district === '全城' ? undefined : district } }" class="home-search">
        <Search :size="17" />
        <span>搜索影片、影院</span>
      </RouterLink>
    </section>

    <div v-if="error" class="mini-error">{{ error }}</div>
    <div v-else-if="loading" class="home-loading">
      <div class="home-banner-skeleton"></div>
      <div class="home-shortcuts-skeleton">
        <span v-for="n in 4" :key="n"></span>
      </div>
    </div>

    <section v-else class="home-banner">
      <div v-if="featured?.backdropUrl" class="home-banner-art" aria-hidden="true">
        <img :src="featured.backdropUrl" alt="" />
      </div>
      <div class="home-banner-copy">
        <span>本周观影提案</span>
        <h1>挑一部好电影，<br />把今晚留给银幕。</h1>
        <RouterLink :to="{ path: '/cinemas', query: { district: district === '全城' ? undefined : district } }">立即选座 <ChevronRight :size="15" /></RouterLink>
      </div>
      <div class="home-banner-stats">
        <div><strong>{{ movies.length }}</strong><span>部热映</span></div>
        <div><strong>{{ averageRating }}</strong><span>平均评分</span></div>
        <div><strong>{{ cinemas.length }}</strong><span>家影院</span></div>
      </div>
    </section>

    <section v-if="offers.length" class="home-offers">
      <div class="mini-section-title">
        <div>
          <span class="mini-eyebrow">TICKET PERKS</span>
          <h2>先领券，再看电影</h2>
        </div>
        <RouterLink to="/account?tab=coupons" class="mini-more">卡包 <ChevronRight :size="14" /></RouterLink>
      </div>
      <RouterLink to="/account?tab=coupons" class="home-offer">
        <div>
          <span>影院专享</span>
          <strong>{{ offers[0].name }}</strong>
          <small>{{ offers[0].cinemaName?.replace('幕间影城 · ', '') }} · 满 {{ (offers[0].minSpend / 100).toFixed(0) }} 元可用</small>
        </div>
        <div class="home-offer-value">
          <strong>¥{{ (offers[0].discountAmount / 100).toFixed(0) }}</strong>
          <span>立即领取</span>
        </div>
      </RouterLink>
    </section>

    <nav class="home-shortcuts" aria-label="购票快捷入口">
      <RouterLink to="/cinemas">
        <span class="quick-icon coral"><Clapperboard :size="20" /></span>
        <strong>电影票</strong>
      </RouterLink>
      <RouterLink to="/cinemas">
        <span class="quick-icon blue"><MapPin :size="20" /></span>
        <strong>附近影院</strong>
      </RouterLink>
      <RouterLink to="/account?tab=coupons">
        <span class="quick-icon mint"><TicketPercent :size="20" /></span>
        <strong>领优惠</strong>
      </RouterLink>
      <RouterLink to="/account?tab=tickets">
        <span class="quick-icon amber"><TicketCheck :size="20" /></span>
        <strong>我的票</strong>
      </RouterLink>
    </nav>

    <section class="mini-section">
      <div class="mini-section-title">
        <div>
          <span class="mini-eyebrow">NOW SHOWING</span>
          <h2>热映影片</h2>
        </div>
        <RouterLink to="/cinemas" class="mini-more">全部 <ChevronRight :size="14" /></RouterLink>
      </div>
      <div v-if="loading" class="mini-movie-scroll">
        <div v-for="n in 4" :key="n" class="mini-poster-skeleton"></div>
      </div>
      <div v-else class="mini-movie-scroll">
        <RouterLink v-for="movie in movies" :key="movie.id" :to="`/movies/${movie.id}`" class="mini-movie-card">
          <div class="mini-poster">
            <img v-if="movie.posterUrl" :src="movie.posterUrl" :alt="movie.title" loading="lazy" />
            <span v-if="movie.rating" class="mini-rating"><Star :size="11" fill="currentColor" /> {{ movie.rating }}</span>
            <span v-if="movie.genres?.length" class="mini-genre">{{ movie.genres[0] }}</span>
          </div>
          <strong>{{ movie.title }}</strong>
          <span class="mini-movie-meta">{{ minutes(movie.durationMinutes) }} · {{ movie.genres?.[0] || '正在热映' }}</span>
          <span class="mini-buy" @click.prevent="ui.toast('先选择影院和场次，再进入选座', 'neutral')">选场次</span>
        </RouterLink>
      </div>
    </section>

    <section class="mini-section">
      <div class="mini-section-title">
        <div>
          <span class="mini-eyebrow">NEARBY CINEMAS</span>
          <h2>影院推荐</h2>
        </div>
        <RouterLink to="/cinemas" class="mini-more">全部 <ChevronRight :size="14" /></RouterLink>
      </div>
      <div class="mini-cinema-list">
        <RouterLink
          v-for="cinema in visibleCinemas.slice(0, 4)"
          :key="cinema.id"
          :to="{ path: '/cinemas', query: { cinemaId: cinema.id } }"
          class="mini-cinema-row"
        >
          <span class="mini-cinema-pin"><MapPin :size="17" /></span>
          <div>
            <strong>{{ cinema.name.replace('幕间影城 · ', '') }}</strong>
            <span>{{ cinema.address }}</span>
          </div>
          <span class="mini-cinema-action">选场次 <ChevronRight :size="14" /></span>
        </RouterLink>
        <div v-if="!visibleCinemas.length" class="mini-empty">
          <span>这个区域暂无影院，试试全城或其他区域。</span>
        </div>
      </div>
    </section>
  </div>
</template>
