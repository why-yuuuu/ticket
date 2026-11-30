import { createRouter, createWebHistory } from 'vue-router'
import HomeView from './views/HomeView.vue'
import CinemaView from './views/CinemaView.vue'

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
      path: '/movies/:id',
      name: 'movie',
      component: () => import('./views/MovieView.vue'),
    },
    {
      path: '/booking/:screeningId',
      name: 'booking',
      component: () => import('./views/BookingView.vue'),
    },
    {
      path: '/account',
      name: 'account',
      component: () => import('./views/AccountView.vue'),
    },
    {
      path: '/ops',
      name: 'ops',
      component: () => import('./views/OpsView.vue'),
    },
    {
      path: '/reviews',
      name: 'reviews',
      component: () => import('./views/ReviewsView.vue'),
    },
    { path: '/:pathMatch(.*)*', redirect: '/' },
  ],
})

export default router
