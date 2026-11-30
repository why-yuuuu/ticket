import { http } from './http'
import type {
  AdminOrder,
  AdminCheckin,
  AdminHall,
  AdminScreening,
  AuthCapabilities,
  AuthResult,
  CheckinResult,
  Cinema,
  CouponClaim,
  CouponOffer,
  CouponTemplate,
  Dashboard,
  HoldResult,
  Movie,
  MyCoupon,
  MovieReview,
  Order,
  Payment,
  ReviewPage,
  ReviewTicket,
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
  async demoLogin(phone: string) {
    return (await http.post<AuthResult>('/auth/demo-login', { phone })).data
  },
  async authCapabilities() {
    return (await http.get<AuthCapabilities>('/auth/capabilities')).data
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
    couponClaimId?: number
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
  async couponOffers(cinemaId?: number) {
    return (
      await http.get<CouponOffer[]>('/coupons/offers', { params: { cinemaId } })
    ).data
  },
  async claimCoupon(templateId: number) {
    return (await http.post<CouponClaim>(`/coupons/${templateId}/claims`)).data
  },
  async myCoupons() {
    return (await http.get<MyCoupon[]>('/me/coupons')).data
  },
  async availableCoupons(cinemaId: number) {
    return (
      await http.get<MyCoupon[]>('/coupons/available', { params: { cinemaId } })
    ).data
  },
  async reviews(params: { movieId?: number; cinemaId?: number; page?: number; size?: number } = {}) {
    return (await http.get<ReviewPage>('/reviews', { params })).data
  },
  async reviewableTickets() {
    return (await http.get<ReviewTicket[]>('/me/reviewable-tickets')).data
  },
  async myReviews() {
    return (await http.get<MovieReview[]>('/me/reviews')).data
  },
  async createReview(payload: { ticketNo: string; rating: number; content: string }) {
    return (await http.post<MovieReview>('/reviews', payload)).data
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
  async adminOrders(cinemaId: number, params: { date?: string; status?: string; q?: string } = {}) {
    return (
      await http.get<AdminOrder[]>(`/admin/cinemas/${cinemaId}/orders`, { params })
    ).data
  },
  async adminScreenings(cinemaId: number, date?: string) {
    return (
      await http.get<AdminScreening[]>(`/admin/cinemas/${cinemaId}/screenings`, { params: { date } })
    ).data
  },
  async createScreening(cinemaId: number, payload: {
    movieId: number
    hallId: number
    startsAt: string
    basePrice: number
    language?: string
    format?: string
  }) {
    return (
      await http.post<AdminScreening>(`/admin/cinemas/${cinemaId}/screenings`, payload)
    ).data
  },
  async closeScreening(cinemaId: number, screeningId: number) {
    await http.post(`/admin/cinemas/${cinemaId}/screenings/${screeningId}/close`)
  },
  async adminHalls(cinemaId: number) {
    return (await http.get<AdminHall[]>(`/admin/cinemas/${cinemaId}/halls`)).data
  },
  async adminCheckins(cinemaId: number) {
    return (await http.get<AdminCheckin[]>(`/admin/cinemas/${cinemaId}/checkins`)).data
  },
  async adminCoupons(cinemaId: number) {
    return (await http.get<CouponTemplate[]>(`/admin/cinemas/${cinemaId}/coupons`)).data
  },
  async createCoupon(
    cinemaId: number,
    payload: {
      name: string
      discountAmount: number
      minSpend: number
      totalStock: number
      startsAt: string
      endsAt: string
    },
  ) {
    return (
      await http.post<CouponTemplate>(`/admin/cinemas/${cinemaId}/coupons`, payload)
    ).data
  },
  async checkin(pickupCode: string, cinemaId: number) {
    return (
      await http.post<CheckinResult>('/checkins', { pickupCode, cinemaId })
    ).data
  },
}
