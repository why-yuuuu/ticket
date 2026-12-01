import { createRouter, createWebHistory } from 'vue-router'
import HomeView from './views/HomeView.vue'
import CinemaView from './views/CinemaView.vue'

const TOKEN_KEY = 'curtain_token'
const USER_KEY = 'curtain_user'

function hasCinemaAdminRole() {
  try {
    const user = JSON.parse(localStorage.getItem(USER_KEY) ?? 'null') as
      | { roles?: string[] }
      | null
    return Boolean(localStorage.getItem(TOKEN_KEY))
      && Boolean(user?.roles?.includes('CINEMA_ADMIN'))
  } catch {
    return false
  }
}

const router = createRouter({
  history: createWebHistory(),
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) return savedPosition
    if (to.path !== from.path) return { top: 0 }
  },
  routes: [
    { path: '/', name: 'home', component: HomeView },
    { path: '/cinemas', name: 'cinemas', component: CinemaView },
    {
      path: '/coupons',
      name: 'coupons',
      component: () => import('./views/CouponView.vue'),
    },
    {
      path: '/movies/:id',
      name: 'movie',
      component: () => import('./views/MovieView.vue'),
      meta: { top: true },
    },
    {
      path: '/booking/:screeningId',
      name: 'booking',
      component: () => import('./views/BookingView.vue'),
      meta: { top: true },
    },
    {
      path: '/pay/:orderNo',
      name: 'payment',
      component: () => import('./views/PaymentView.vue'),
      meta: { top: true },
    },
    {
      path: '/account',
      name: 'account',
      component: () => import('./views/AccountView.vue'),
      meta: { top: true },
    },
    {
      path: '/ops',
      name: 'ops',
      component: () => import('./views/OpsView.vue'),
    },
    {
      path: '/reviews',
      name: 'reviews',
      redirect: (to) => {
        const movieId = Number(to.query.movieId)
        return movieId
          ? {
              path: `/movies/${movieId}`,
              query: {
                ...(to.query.ticket ? { ticket: String(to.query.ticket) } : {}),
                tab: 'reviews',
              },
            }
          : { path: '/' }
      },
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

router.beforeEach((to) => {
  const isCinemaAdmin = hasCinemaAdminRole()
  if (to.path.startsWith('/ops')) {
    return isCinemaAdmin ? true : { path: '/' }
  }
  return isCinemaAdmin ? { path: '/ops' } : true
})

export default router
