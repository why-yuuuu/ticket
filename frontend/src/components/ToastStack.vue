<script setup lang="ts">
import { Check, Info, TriangleAlert, X } from 'lucide-vue-next'
import { useUiStore } from '../stores/ui'

const ui = useUiStore()
</script>

<template>
  <div class="toast-stack" aria-live="polite">
    <div v-for="item in ui.toasts" :key="item.id" class="toast" :class="`toast-${item.kind}`">
      <Check v-if="item.kind === 'success'" :size="17" />
      <TriangleAlert v-else-if="item.kind === 'error'" :size="17" />
      <Info v-else :size="17" />
      <span>{{ item.message }}</span>
      <button
        class="toast-close"
        aria-label="关闭提示"
        @click="ui.toasts = ui.toasts.filter((toast) => toast.id !== item.id)"
      >
        <X :size="14" />
      </button>
    </div>
  </div>
</template>
