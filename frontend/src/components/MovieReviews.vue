<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import {
  CalendarDays,
  MapPin,
  MessageSquareText,
  PenLine,
  Star,
  TicketCheck,
  X,
} from 'lucide-vue-next'
import { api } from '../api'
import { apiError } from '../api/http'
import type { MovieReview, ReviewAggregate, ReviewTicket } from '../api/types'
import { fullDateTime } from '../lib/format'
import { useAuthStore } from '../stores/auth'
import { useUiStore } from '../stores/ui'

const props = defineProps<{
  movieId: number
  movieTitle: string
  composeTicket?: string
}>()

const auth = useAuthStore()
const ui = useUiStore()
const items = ref<MovieReview[]>([])
const aggregate = ref<ReviewAggregate | null>(null)
const total = ref(0)
const page = ref(1)
const size = 5
const loading = ref(true)
const loadingMore = ref(false)
const error = ref('')
const composeOpen = ref(false)
const reviewTickets = ref<ReviewTicket[]>([])
const composeLoading = ref(false)
const submitting = ref(false)
const composeError = ref('')
const filter = ref<'all' | 'positive' | 'negative'>('all')
const form = reactive({
  ticketNo: '',
  rating: 5,
  content: '',
})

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
const positiveCount = computed(() => {
  const data = aggregate.value
  return data ? data.fiveStar + data.fourStar : 0
})
const negativeCount = computed(() => {
  const data = aggregate.value
  return data ? data.twoStar + data.oneStar : 0
})
const visibleItems = computed(() => {
  if (filter.value === 'positive') return items.value.filter((item) => item.rating >= 4)
  if (filter.value === 'negative') return items.value.filter((item) => item.rating <= 2)
  return items.value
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
      movieId: props.movieId,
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

async function openCompose(ticketNo = '') {
  if (!auth.isLoggedIn) {
    ui.openLogin()
    return
  }
  composeOpen.value = true
  composeError.value = ''
  composeLoading.value = true
  try {
    reviewTickets.value = (await api.reviewableTickets()).filter(
      (ticket) => ticket.movieId === props.movieId,
    )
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
    composeError.value = '请选择一张本片已核销的票券'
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
  await load()
  if (props.composeTicket && auth.isLoggedIn) await openCompose(props.composeTicket)
})
watch(() => props.movieId, () => load())
</script>

<template>
  <section class="movie-review-section">
    <header class="movie-review-head">
      <div>
        <span class="section-kicker">AUDIENCE NOTES</span>
        <h2>观众热评</h2>
        <p>来自 {{ total }} 条核销票的真实观后感</p>
      </div>
      <button class="btn btn-primary btn-sm" @click="openCompose()">
        <PenLine :size="15" />
        写观后感
      </button>
    </header>

    <div class="movie-review-filters" role="group" aria-label="影评筛选">
      <button :class="{ active: filter === 'all' }" @click="filter = 'all'">
        全部 {{ total }}
      </button>
      <button :class="{ active: filter === 'positive' }" @click="filter = 'positive'">
        好评 {{ positiveCount }}
      </button>
      <button :class="{ active: filter === 'negative' }" @click="filter = 'negative'">
        差评 {{ negativeCount }}
      </button>
    </div>

    <div class="movie-review-summary">
      <div class="movie-review-score">
        <strong>{{ aggregate?.average || '—' }}</strong>
        <span>/ 5</span>
        <div class="review-stars">
          <Star
            v-for="star in 5"
            :key="star"
            :size="14"
            :fill="star <= Math.round(aggregate?.average ?? 0) ? 'currentColor' : 'none'"
          />
        </div>
      </div>
      <div class="movie-review-bars">
        <div v-for="row in ratingRows" :key="row.label">
          <span>{{ row.label }}</span>
          <span class="rating-bar">
            <i :style="{ width: `${aggregate?.total ? (row.value / aggregate.total) * 100 : 0}%` }"></i>
          </span>
          <strong>{{ row.value }}</strong>
        </div>
      </div>
      <div class="movie-review-rule">
        <TicketCheck :size="15" />
        <span>仅核销票可评价，一票一评</span>
      </div>
    </div>

    <div v-if="error" class="error-banner">{{ error }}</div>
    <div v-if="loading" class="movie-review-loading">
      <div v-for="n in 3" :key="n" class="list-skeleton"></div>
    </div>
    <div v-else-if="!visibleItems.length" class="movie-review-empty">
      <MessageSquareText :size="29" />
      <strong>还没有{{ filter === 'all' ? '' : filter === 'positive' ? '好评' : '差评' }}</strong>
      <span>散场后，把灯亮起前的心情留在这里。</span>
    </div>
    <div v-else class="movie-review-list">
      <article v-for="review in visibleItems" :key="review.id" class="movie-review-item">
        <header>
          <div class="review-author">
            <span>{{ review.nickname?.slice(-1) || '观' }}</span>
            <div>
              <strong>{{ review.nickname }}</strong>
              <small><MapPin :size="10" /> {{ review.cinemaName }}</small>
            </div>
          </div>
          <div class="movie-review-stars">
            <Star
              v-for="star in 5"
              :key="star"
              :size="13"
              :fill="star <= review.rating ? 'currentColor' : 'none'"
            />
            <span>{{ review.rating }}.0</span>
          </div>
        </header>
        <p>{{ review.content }}</p>
        <footer>
          <span><CalendarDays :size="11" /> {{ fullDateTime(review.createdAt) }}</span>
          <span>已核销观影</span>
        </footer>
      </article>
      <button
        v-if="hasMore && filter === 'all'"
        class="movie-review-more"
        :disabled="loadingMore"
        @click="loadMore"
      >
        {{ loadingMore ? '正在加载' : '查看更多影评' }}
      </button>
    </div>

    <div v-if="composeOpen" class="modal-backdrop" @click.self="composeOpen = false">
      <section class="review-compose-modal" role="dialog" aria-modal="true">
        <button class="modal-close icon-btn" aria-label="关闭" @click="composeOpen = false">
          <X :size="19" />
        </button>
        <span class="section-kicker">AFTER THE CREDITS</span>
        <h2>写一张观后感</h2>
        <p>{{ movieTitle }} · 只展示本片已核销且还没评价的票券。</p>
        <div v-if="composeLoading" class="review-compose-loading">正在读取可评价票券…</div>
        <div v-else-if="!reviewTickets.length" class="empty-panel review-compose-empty">
          <TicketCheck :size="29" />
          <h3>暂无可评价的票券</h3>
          <p>先在影院完成本片票券核销，散场后再回来写。</p>
        </div>
        <form v-else class="review-form" @submit.prevent="submit">
          <label class="field">
            <span>观影票券</span>
            <select v-model="form.ticketNo">
              <option v-for="ticket in reviewTickets" :key="ticket.ticketNo" :value="ticket.ticketNo">
                {{ ticket.cinemaName }} · {{ fullDateTime(ticket.startsAt) }}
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
            {{ submitting ? '发布中' : '发布观后感' }}
          </button>
        </form>
      </section>
    </div>
  </section>
</template>
