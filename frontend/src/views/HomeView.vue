<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { CirclePlay, MapPin, MoveRight, Sparkles, TicketCheck } from 'lucide-vue-next'
import PosterCard from '../components/PosterCard.vue'
import { api } from '../api'
import { apiError } from '../api/http'
import type { Cinema, Movie, RecommendationResult } from '../api/types'
import { minutes } from '../lib/format'

const movies = ref<Movie[]>([])
const cinemas = ref<Cinema[]>([])
const recommendation = ref<RecommendationResult | null>(null)
const loading = ref(true)
const error = ref('')

const lead = computed(() => movies.value.find((movie) => movie.id === 1) ?? movies.value[0])
const averageRating = computed(() => {
  if (!movies.value.length) return '--'
  const rated = movies.value.filter((movie) => movie.rating)
  return (rated.reduce((sum, movie) => sum + Number(movie.rating), 0) / rated.length).toFixed(1)
})

onMounted(async () => {
  try {
    const [movieList, cinemaList, recommended] = await Promise.all([
      api.movies(),
      api.cinemas(),
      api.recommend(undefined, 4),
    ])
    movies.value = movieList
    cinemas.value = cinemaList
    recommendation.value = recommended
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
  }
})
</script>

<template>
  <div class="home-view">
    <section v-if="lead" class="hero">
      <img class="hero-backdrop" :src="lead.posterUrl" alt="" aria-hidden="true" />
      <div class="hero-shade"></div>
      <div class="hero-content page">
        <div class="hero-copy">
          <div class="eyebrow"><span></span> NOW SHOWING · 正在热映</div>
          <h1>{{ lead.title }}</h1>
          <p class="hero-original">{{ lead.originalTitle }}</p>
          <div class="hero-facts">
            <span class="hero-score">{{ lead.rating }}</span>
            <span>{{ minutes(lead.durationMinutes) }}</span>
            <span>{{ lead.releaseDate?.slice(0, 4) }}</span>
            <span class="format-tag">IMAX</span>
          </div>
          <p class="hero-synopsis">{{ lead.synopsis }}</p>
          <div class="hero-actions">
            <RouterLink :to="`/movies/${lead.id}`" class="btn btn-primary btn-lg">
              <TicketCheck :size="18" />
              选座购票
            </RouterLink>
            <a href="#now-showing" class="btn btn-outline btn-lg">
              <CirclePlay :size="18" />
              更多影片
            </a>
          </div>
        </div>

        <aside class="hero-side">
          <div class="hero-side-label">今晚，入戏</div>
          <p>一张票，两小时，把日常留在幕外。</p>
          <div class="hero-stat-row">
            <div>
              <strong>{{ cinemas.length }}</strong>
              <span>家影院</span>
            </div>
            <div>
              <strong>{{ movies.length }}</strong>
              <span>部热映</span>
            </div>
            <div>
              <strong>{{ averageRating }}</strong>
              <span>平均口碑</span>
            </div>
          </div>
        </aside>
      </div>
      <div class="hero-ticker">
        <span>实时座位</span>
        <span>10 分钟占座</span>
        <span>模拟支付</span>
        <span>影院取票</span>
      </div>
    </section>

    <div v-if="error" class="page error-banner">{{ error }}</div>

    <section id="now-showing" class="page section movie-section">
      <div class="section-head">
        <div>
          <span class="section-kicker">CURATED FOR TONIGHT</span>
          <h2>正在热映</h2>
        </div>
        <p>从银幕上的另一个世界，借走两个小时。</p>
      </div>

      <div v-if="loading" class="poster-grid skeleton-grid">
        <div v-for="n in 6" :key="n" class="poster-skeleton"></div>
      </div>
      <div v-else class="poster-grid">
        <PosterCard
          v-for="(movie, index) in movies"
          :key="movie.id"
          :movie="movie"
          :featured="index === 0"
        />
      </div>
    </section>

    <section class="page section discovery">
      <div class="recommend-panel">
        <div class="recommend-head">
          <span class="recommend-icon"><Sparkles :size="18" /></span>
          <div>
            <span class="section-kicker">RECOMMENDATION</span>
            <h2>今晚看什么</h2>
          </div>
          <span class="algo-chip">{{ recommendation?.algorithmVersion || 'rules-v1' }}</span>
        </div>
        <p class="recommend-reason">
          {{ recommendation?.reason || '结合当前热映影片口碑排序' }}
        </p>
        <div class="recommend-list">
          <RouterLink
            v-for="(movie, index) in recommendation?.movies"
            :key="movie.id"
            :to="`/movies/${movie.id}`"
            class="recommend-row"
          >
            <span class="recommend-index">{{ String(index + 1).padStart(2, '0') }}</span>
            <img v-if="movie.posterUrl" :src="movie.posterUrl" :alt="movie.title" />
            <div>
              <strong>{{ movie.title }}</strong>
              <span>{{ movie.rating }} 分 · {{ minutes(movie.durationMinutes) }}</span>
            </div>
            <MoveRight :size="17" />
          </RouterLink>
        </div>
      </div>

      <div class="cinema-panel">
        <div class="cinema-head">
          <div>
            <span class="section-kicker">ACROSS THE CITY</span>
            <h2>八家幕间，就近入场</h2>
          </div>
          <MapPin :size="20" />
        </div>
        <p class="cinema-intro">
          从静安到前滩，每一块银幕都为今晚留了位置。
        </p>
        <div class="cinema-list">
          <div v-for="(cinema, index) in cinemas.slice(0, 5)" :key="cinema.id" class="cinema-row">
            <span class="cinema-no">{{ String(index + 1).padStart(2, '0') }}</span>
            <div>
              <strong>{{ cinema.name }}</strong>
              <span>{{ cinema.address }}</span>
            </div>
            <span class="cinema-hall">3 厅</span>
          </div>
        </div>
        <div v-if="cinemas.length > 5" class="cinema-more">
          另有 {{ cinemas.length - 5 }} 家影院可选
        </div>
      </div>
    </section>

    <section class="page section cinema-strip">
      <div class="strip-label">
        <span class="section-kicker">ALL VENUES</span>
        <h2>全城影院</h2>
      </div>
      <div class="venue-scroll">
        <RouterLink
          v-for="cinema in cinemas"
          :key="cinema.id"
          :to="`/movies/${movies[0]?.id ?? 1}`"
          class="venue-card"
        >
          <span class="venue-icon"><MapPin :size="17" /></span>
          <strong>{{ cinema.name.replace('幕间影城 · ', '') }}</strong>
          <span>{{ cinema.address }}</span>
        </RouterLink>
      </div>
    </section>
  </div>
</template>
