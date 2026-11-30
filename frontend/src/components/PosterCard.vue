<script setup lang="ts">
import { RouterLink } from 'vue-router'
import { Star } from 'lucide-vue-next'
import type { Movie } from '../api/types'
import { minutes } from '../lib/format'

defineProps<{
  movie: Movie
  featured?: boolean
}>()
</script>

<template>
  <RouterLink
    :to="`/movies/${movie.id}`"
    class="poster-card"
    :class="{ featured }"
  >
    <div class="poster-frame">
      <img
        v-if="movie.posterUrl"
        :src="movie.posterUrl"
        :alt="`${movie.title} 海报`"
        loading="lazy"
      />
      <div v-else class="poster-fallback">{{ movie.title.slice(0, 1) }}</div>
      <span v-if="movie.rating" class="rating-badge">
        <Star :size="13" fill="currentColor" />
        {{ movie.rating }}
      </span>
    </div>
    <div class="poster-meta">
      <h3>{{ movie.title }}</h3>
      <p>
        {{ movie.originalTitle || movie.title }}
        <span class="meta-dot">·</span>
        {{ minutes(movie.durationMinutes) }}
      </p>
    </div>
  </RouterLink>
</template>
