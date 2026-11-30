<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import {
  CalendarDays,
  ChevronDown,
  Film,
  LoaderCircle,
  MapPin,
  MessageSquareText,
  PenLine,
  Star,
  TicketCheck,
  X,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type {
  Cinema,
  Movie,
  MovieReview,
  ReviewAggregate,
  ReviewTicket,
} from '../api/types'
import { fullDateTime } from '../lib/format'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'

const route = useRoute()
const auth = useAuthStore()
const ui = useUiStore()
const movies = ref<Movie[]>([])
const cinemas = ref<Cinema[]>([])
const items = ref<MovieReview[]>([])
const aggregate = ref<ReviewAggregate | null>(null)
const total = ref(0)
const page = ref(1)
const size = 8
const movieId = ref<number | ''>(Number(route.query.movieId) || '')
const cinemaId = ref<number | ''>(Number(route.query.cinemaId) || '')
const loading = ref(true)
const loadingMore = ref(false)
const error = ref('')
const composeOpen = ref(false)
const reviewTickets = ref<ReviewTicket[]>([])
const composeLoading = ref(false)
const submitting = ref(false)
const composeError = ref('')
const form = reactive({
  ticketNo: '',
  rating: 5,
  content: '',
})

const selectedMovie = computed(() => movies.value.find((movie) => movie.id === movieId.value))
const hasMore = computed(() => items.value.length < total.value)
const ratingRows = computed(() => {
  const data = aggregate.value
  if (!data) return []
  return [
    { label: '5 星', value: data.fiveStar },
    { label: '4 星', value: data.fourStar },
    { label: '3 星', value: data.threeStar },
    { label: '2 星', value: data.twoStar },
    { label: '1 星', value: data.oneStar },
  ]
})

async function load(reset = true) {
  if (reset) {
    loading.value = true
    page.value = 1
    error.value = ''
  } else {
    loadingMore.value = true
  }
  try {
    const result = await api.reviews({
      movieId: movieId.value || undefined,
      cinemaId: cinemaId.value || undefined,
      page: page.value,
      size,
    })
    items.value = reset ? result.items : [...items.value, ...result.items]
    total.value = result.total
    aggregate.value = result.aggregate
  } catch (err) {
    error.value = apiError(err)
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

async function loadMore() {
  page.value += 1
  await load(false)
}

function applyFilters() {
  load()
}

async function openCompose(ticketNo = '') {
  if (!auth.isLoggedIn) {
    ui.openLogin()
    return
  }
  composeOpen.value = true
  composeError.value = ''
  composeLoading.value = true
  try {
    reviewTickets.value = await api.reviewableTickets()
    form.ticketNo = ticketNo || reviewTickets.value[0]?.ticketNo || ''
  } catch (err) {
    composeError.value = apiError(err)
  } finally {
    composeLoading.value = false
  }
}

async function submit() {
  composeError.value = ''
  if (!form.ticketNo) {
    composeError.value = '请选择一张已核销的票券'
    return
  }
  if (form.content.trim().length < 5) {
    composeError.value = '观后感至少写 5 个字'
    return
  }
  submitting.value = true
  try {
    await api.createReview({
      ticketNo: form.ticketNo,
      rating: form.rating,
      content: form.content.trim(),
    })
    composeOpen.value = false
    form.content = ''
    form.rating = 5
    ui.toast('观后感已发布', 'success')
    await load()
  } catch (err) {
    composeError.value = apiError(err)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  const [movieList, cinemaList] = await Promise.all([
    api.movies(),
    api.cinemas(),
  ])
  movies.value = movieList
  cinemas.value = cinemaList
  if (route.query.ticket && auth.isLoggedIn) openCompose(String(route.query.ticket))
  await load()
})
</script>

<template>
  <div class="reviews-view page page-top">
    <header class="reviews-head">
      <div>
        <span class="section-kicker">AUDIENCE NOTES</span>
        <h1>{{ selectedMovie ? `${selectedMovie.title} · 观影口碑` : '散场之后，说说你看到的' }}</h1>
        <p>每张核销票只对应一条真实观后感，让评分从真实的观影经历里长出来。</p>
      </div>
      <button class="btn btn-primary" @click="openCompose()">
        <PenLine :size="16" />
        写观后感
      </button>
    </header>

    <div class="review-toolbar">
      <label class="select-field">
        <Film :size="15" />
        <select v-model="movieId" @change="applyFilters">
          <option value="">全部影片</option>
          <option v-for="movie in movies" :key="movie.id" :value="movie.id">
            {{ movie.title }}
          </option>
        </select>
      </label>
      <label class="select-field">
        <MapPin :size="15" />
        <select v-model="cinemaId" @change="applyFilters">
          <option value="">全部影院</option>
          <option v-for="cinema in cinemas" :key="cinema.id" :value="cinema.id">
            {{ cinema.name }}
          </option>
        </select>
      </label>
      <span class="review-result-count">{{ total }} 条真实观后感</span>
    </div>

    <div v-if="error" class="error-banner">{{ error }}</div>
    <div v-if="loading" class="review-loading">
      <div v-for="n in 3" :key="n" class="list-skeleton"></div>
    </div>
    <div v-else class="reviews-layout">
      <section class="review-list">
        <div v-if="!items.length" class="empty-panel review-empty">
          <MessageSquareText :size="34" />
          <h3>还没有观后感</h3>
          <p>等第一场散场，把灯亮起前的心情留在这里。</p>
          <button class="btn btn-primary btn-sm" @click="openCompose()">写第一条</button>
        </div>
        <article v-for="review in items" :key="review.id" class="review-card">
          <header>
            <div class="review-author">
              <span>{{ review.nickname?.slice(-1) || '观' }}</span>
              <div>
                <strong>{{ review.nickname }}</strong>
                <small>{{ review.movieTitle }}</small>
              </div>
            </div>
            <div class="review-rating">
              <Star
                v-for="star in 5"
                :key="star"
                :size="14"
                :fill="star <= review.rating ? 'currentColor' : 'none'"
              />
            </div>
          </header>
          <p>{{ review.content }}</p>
          <footer>
            <span><MapPin :size="12" /> {{ review.cinemaName }}</span>
            <span><CalendarDays :size="12" /> {{ fullDateTime(review.createdAt) }}</span>
          </footer>
        </article>
        <button v-if="hasMore" class="btn btn-ghost review-more" :disabled="loadingMore" @click="loadMore">
          <LoaderCircle v-if="loadingMore" class="spin" :size="15" />
          <ChevronDown v-else :size="15" />
          {{ loadingMore ? '正在加载' : '查看更多' }}
        </button>
      </section>

      <aside class="review-summary">
        <span class="section-kicker">THE VERDICT</span>
        <div class="review-average">
          <strong>{{ aggregate?.average || '—' }}</strong>
          <span>/ 5</span>
        </div>
        <div class="review-stars">
          <Star
            v-for="star in 5"
            :key="star"
            :size="17"
            :fill="star <= Math.round(aggregate?.average ?? 0) ? 'currentColor' : 'none'"
          />
        </div>
        <p>来自 {{ aggregate?.total || 0 }} 张核销票的观后感</p>
        <div class="rating-distribution">
          <div v-for="row in ratingRows" :key="row.label">
            <span>{{ row.label }}</span>
            <span class="rating-bar"><i :style="{ width: `${aggregate?.total ? (row.value / aggregate.total) * 100 : 0}%` }"></i></span>
            <strong>{{ row.value }}</strong>
          </div>
        </div>
        <div class="review-rule">
          <TicketCheck :size="16" />
          <p>只有影院核销后的票券才能评价，一张票只能发布一次。</p>
        </div>
      </aside>
    </div>

    <div v-if="composeOpen" class="modal-backdrop" @click.self="composeOpen = false">
      <section class="review-compose-modal" role="dialog" aria-modal="true">
        <button class="modal-close icon-btn" aria-label="关闭" @click="composeOpen = false">
          <X :size="19" />
        </button>
        <span class="section-kicker">AFTER THE CREDITS</span>
        <h2>写一张观后感</h2>
        <p>只展示已核销且还没评价的票券。</p>
        <div v-if="composeLoading" class="review-compose-loading">
          <LoaderCircle class="spin" :size="22" />
        </div>
        <div v-else-if="!reviewTickets.length" class="empty-panel review-compose-empty">
          <TicketCheck :size="29" />
          <h3>暂无可评价的票券</h3>
          <p>先在影院完成核销，散场后再回来写。</p>
        </div>
        <form v-else class="review-form" @submit.prevent="submit">
          <label class="field">
            <span>观影票券</span>
            <select v-model="form.ticketNo">
              <option v-for="ticket in reviewTickets" :key="ticket.ticketNo" :value="ticket.ticketNo">
                {{ ticket.movieTitle }} · {{ ticket.cinemaName }} · {{ fullDateTime(ticket.startsAt) }}
              </option>
            </select>
          </label>
          <div class="rating-input" role="group" aria-label="评分">
            <span>这次观影，你会给几颗星？</span>
            <div>
              <button
                v-for="star in 5"
                :key="star"
                type="button"
                :class="{ active: star <= form.rating }"
                :aria-label="`${star} 星`"
                @click="form.rating = star"
              >
                <Star :size="22" :fill="star <= form.rating ? 'currentColor' : 'none'" />
              </button>
            </div>
          </div>
          <label class="field">
            <span>观后感</span>
            <textarea v-model="form.content" maxlength="1000" rows="5" placeholder="哪一个镜头让你记住了这部电影？"></textarea>
          </label>
          <p v-if="composeError" class="form-error">{{ composeError }}</p>
          <button class="btn btn-primary btn-block" :disabled="submitting" type="submit">
            <LoaderCircle v-if="submitting" class="spin" :size="16" />
            {{ submitting ? '发布中' : '发布观后感' }}
          </button>
        </form>
      </section>
    </div>
  </div>
</template>
