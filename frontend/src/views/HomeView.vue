<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ChevronRight, MapPin, Star, TicketCheck } from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, Movie } from '../api/types'
import { minutes } from '../lib/format'

const movies = ref<Movie[]>([])
const cinemas = ref<Cinema[]>([])
const loading = ref(true)
const error = ref('')

const averageRating = computed(() => {
  if (!movies.value.length) return '--'
  const rated = movies.value.filter((movie) => movie.rating)
  return (rated.reduce((sum, movie) => sum + Number(movie.rating), 0) / rated.length).toFixed(1)
})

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
})
</script>

<template>
  <div class="home-view mini-home">
    <section class="mini-hero">
      <div class="mini-hero-copy">
        <span class="mini-eyebrow">CURTAIN · MOVIE TICKETS</span>
        <h1>今晚，<br />去银幕里坐一会儿。</h1>
        <p>选座、领券、取票，用一张票换两个小时。</p>
      </div>
      <div class="mini-hero-stats">
        <div><strong>{{ movies.length }}</strong><span>部热映</span></div>
        <div><strong>{{ cinemas.length }}</strong><span>家影院</span></div>
        <div><strong>{{ averageRating }}</strong><span>平均评分</span></div>
      </div>
      <span class="mini-hero-ring"></span>
    </section>

    <div v-if="error" class="mini-error">{{ error }}</div>

    <section class="mini-quick">
      <RouterLink to="/cinemas" class="quick-card quick-coral">
        <span class="quick-icon coral"><MapPin :size="21" /></span>
        <div><strong>电影票</strong><span>选影院，挑一个好位置</span></div>
        <ChevronRight :size="16" />
      </RouterLink>
      <RouterLink to="/account?tab=coupons" class="quick-card quick-mint">
        <span class="quick-icon mint"><TicketCheck :size="21" /></span>
        <div><strong>领券中心</strong><span>先领优惠，再买票</span></div>
        <ChevronRight :size="16" />
      </RouterLink>
    </section>

    <section class="mini-section">
      <div class="mini-section-title">
        <div>
          <span class="mini-eyebrow">NOW SHOWING</span>
          <h2>热映影片</h2>
        </div>
        <span class="mini-count">{{ movies.length }} 部</span>
      </div>
      <div v-if="loading" class="mini-movie-scroll">
        <div v-for="n in 4" :key="n" class="mini-poster-skeleton"></div>
      </div>
      <div v-else class="mini-movie-scroll">
        <RouterLink v-for="movie in movies" :key="movie.id" :to="`/movies/${movie.id}`" class="mini-movie-card">
          <div class="mini-poster">
            <img v-if="movie.posterUrl" :src="movie.posterUrl" :alt="movie.title" loading="lazy" />
            <span v-if="movie.rating" class="mini-rating"><Star :size="11" fill="currentColor" /> {{ movie.rating }}</span>
          </div>
          <strong>{{ movie.title }}</strong>
          <span class="mini-movie-meta">{{ minutes(movie.durationMinutes) }}</span>
          <button class="mini-buy">购票</button>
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
          v-for="cinema in cinemas.slice(0, 4)"
          :key="cinema.id"
          :to="`/cinemas`"
          class="mini-cinema-row"
        >
          <span class="mini-cinema-pin"><MapPin :size="17" /></span>
          <div>
            <strong>{{ cinema.name.replace('幕间影城 · ', '') }}</strong>
            <span>{{ cinema.address }}</span>
          </div>
          <ChevronRight :size="15" />
        </RouterLink>
      </div>
    </section>
  </div>
</template>
