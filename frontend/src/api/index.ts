import { http } from './http'
import type {
  AdminOrder,
  AuthResult,
  CheckinResult,
  Cinema,
  Dashboard,
  HoldResult,
  Movie,
  Order,
  Payment,
  RecommendationResult,
  Screening,
  SeatMap,
  Ticket,
  User,
} from './types'

export const api = {
  async login(phone: string, password: string) {
    return (await http.post<AuthResult>('/auth/login', { phone, password })).data
  },
  async demoLogin(phone: string, password: string) {
    return (await http.post<AuthResult>('/auth/demo-login', { phone, password })).data
  },
  async register(phone: string, password: string, nickname: string) {
    return (await http.post<AuthResult>('/auth/register', { phone, password, nickname })).data
  },
  async me() {
    return (await http.get<User>('/me')).data
  },
  async movies(status = 'SHOWING') {
    return (await http.get<Movie[]>('/movies', { params: { status } })).data
  },
  async movie(id: number | string) {
    return (await http.get<Movie>(`/movies/${id}`)).data
  },
  async cinemas() {
    return (await http.get<Cinema[]>('/cinemas', { params: { cityCode: '310000' } })).data
  },
  async screenings(params: { movieId?: number; cinemaId?: number; date?: string } = {}) {
    return (await http.get<Screening[]>('/screenings', { params })).data
  },
  async screening(id: number | string) {
    return (await http.get<Screening>(`/screenings/${id}`)).data
  },
  async seats(screeningId: number | string) {
    return (await http.get<SeatMap>(`/screenings/${screeningId}/seats`)).data
  },
  async holdSeats(screeningId: number, seatIds: number[]) {
    return (
      await http.post<HoldResult>(`/screenings/${screeningId}/seat-holds`, {
        seatIds,
        clientRequestId: crypto.randomUUID(),
      })
    ).data
  },
  async createOrder(payload: {
    holdToken: string
    contactName: string
    contactPhone: string
    idempotencyKey: string
  }) {
    return (await http.post<Order>('/orders', payload)).data
  },
  async orders() {
    return (await http.get<Order[]>('/me/orders')).data
  },
  async pay(orderNo: string) {
    return (await http.post<Payment>(`/orders/${orderNo}/pay`)).data
  },
  async cancelOrder(orderNo: string) {
    await http.post(`/orders/${orderNo}/cancel`)
  },
  async tickets() {
    return (await http.get<Ticket[]>('/me/tickets')).data
  },
  async recommend(preferredGenre: string | undefined, limit = 6) {
    return (
      await http.post<RecommendationResult>('/recommendations', {
        preferredGenre,
        limit,
      })
    ).data
  },
  async myCinemas() {
    return (await http.get<Cinema[]>('/admin/my-cinemas')).data
  },
  async dashboard(cinemaId: number, date: string) {
    return (
      await http.get<Dashboard>(`/admin/cinemas/${cinemaId}/dashboard`, { params: { date } })
    ).data
  },
  async adminOrders(cinemaId: number, date: string) {
    return (
      await http.get<AdminOrder[]>(`/admin/cinemas/${cinemaId}/orders`, { params: { date } })
    ).data
  },
  async checkin(pickupCode: string, cinemaId: number) {
    return (
      await http.post<CheckinResult>('/checkins', { pickupCode, cinemaId })
    ).data
  },
}
