import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { api } from '../api'
import type { User } from '../api/types'

const TOKEN_KEY = 'curtain_token'
const USER_KEY = 'curtain_user'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) ?? '')
  const initialUser = localStorage.getItem(USER_KEY)
  const user = ref<User | null>(initialUser ? JSON.parse(initialUser) : null)
  const isLoggedIn = computed(() => Boolean(token.value && user.value))

  function setSession(nextToken: string, nextUser: User) {
    token.value = nextToken
    user.value = nextUser
    localStorage.setItem(TOKEN_KEY, nextToken)
    localStorage.setItem(USER_KEY, JSON.stringify(nextUser))
  }

  async function login(phone: string, password: string) {
    const result = await api.login(phone, password)
    setSession(result.token, result.user)
    return result.user
  }

  async function register(
    phone: string,
    password: string,
    nickname: string,
    accountType: 'USER' | 'CINEMA_ADMIN' = 'USER',
    cinemaId?: number,
  ) {
    const result = await api.register(phone, password, nickname, accountType, cinemaId)
    setSession(result.token, result.user)
    return result.user
  }

  async function fetchMe() {
    try {
      const current = await api.me()
      user.value = current
      localStorage.setItem(USER_KEY, JSON.stringify(current))
    } catch {
      logout()
    }
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  }

  return { token, user, isLoggedIn, setSession, login, register, fetchMe, logout }
})
