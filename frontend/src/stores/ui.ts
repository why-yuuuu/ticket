import { ref } from 'vue'
import { defineStore } from 'pinia'

export interface Toast {
  id: number
  message: string
  kind: 'success' | 'error' | 'neutral'
}

export const useUiStore = defineStore('ui', () => {
  const loginOpen = ref(false)
  const toasts = ref<Toast[]>([])
  let nextId = 1

  function openLogin() {
    loginOpen.value = true
  }

  function closeLogin() {
    loginOpen.value = false
  }

  function toast(message: string, kind: Toast['kind'] = 'neutral') {
    const id = nextId++
    toasts.value.push({ id, message, kind })
    window.setTimeout(() => {
      toasts.value = toasts.value.filter((item) => item.id !== id)
    }, 4200)
  }

  return { loginOpen, toasts, openLogin, closeLogin, toast }
})
