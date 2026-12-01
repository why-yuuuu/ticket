import { http } from './http'
import type {
  AdminOrder,
  AdminCheckin,
  AdminHall,
  AdminReview,
  AdminScreening,
  AdminScreeningSeats,
  AdminStatistics,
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
  RegisterCinema,
  Screening,
  SeatMap,
  Ticket,
  User,
} from './types'

interface MoviePayload {
  title: string
  originalTitle: string
  posterUrl?: string
  backdropUrl?: string
  synopsis: string
  durationMinutes: number
  releaseDate?: string
  genre?: string
  director?: string
  cast?: string
}

interface HallPayload {
  name: string
  seatRows: number
  seatColumns: number
  screenType?: string
}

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
  async register(
    phone: string,
    password: string,
    nickname: string,
    accountType: 'USER' | 'CINEMA_ADMIN' = 'USER',
    cinemaId?: number,
  ) {
    return (
      await http.post<AuthResult>('/auth/register', {
        phone,
        password,
        nickname,
        accountType,
        cinemaId,
      })
    ).data
  },
  async registerCinemas() {
    return (await http.get<RegisterCinema[]>('/auth/register-cinemas')).data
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
  async adminMovies() {
    return (await http.get<Movie[]>('/movies')).data
  },
  async createMovie(payload: MoviePayload) {
    return (await http.post<Movie>('/admin/movies', payload)).data
  },
  async updateMovie(id: number, payload: MoviePayload) {
    return (await http.put<Movie>(`/admin/movies/${id}`, payload)).data
  },
  async updateMovieStatus(id: number, status: string) {
    return (await http.post<Movie>(`/admin/movies/${id}/status`, { status })).data
  },
  async uploadMovieImage(file: File) {
    const form = new FormData()
    form.append('file', file)
    return (await http.post<{ url: string }>('/admin/media/movies', form)).data
  },
  async favorites() {
    return (await http.get<Movie[]>('/me/favorites')).data
  },
  async favoriteState(movieId: number | string) {
    return (await http.get<{ favorite: boolean }>(`/movies/${movieId}/favorite`)).data
  },
  async addFavorite(movieId: number | string) {
    return (await http.post<{ favorite: boolean }>(`/movies/${movieId}/favorite`)).data
  },
  async removeFavorite(movieId: number | string) {
    return (await http.delete<{ favorite: boolean }>(`/movies/${movieId}/favorite`)).data
  },
  async cinemas(cityCode = '310000') {
    return (
      await http.get<Cinema[]>('/cinemas', {
        params: cityCode ? { cityCode } : undefined,
      })
    ).data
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
  async order(orderNo: string) {
    return (await http.get<Order>(`/orders/${orderNo}`)).data
  },
  async pay(orderNo: string) {
    return (await http.post<Payment>(`/orders/${orderNo}/pay`)).data
  },
  async cancelOrder(orderNo: string) {
    await http.post(`/orders/${orderNo}/cancel`)
  },
  async updateOrderCoupon(orderNo: string, couponClaimId: number | null) {
    return (
      await http.post<Order>(`/orders/${orderNo}/coupon`, { couponClaimId })
    ).data
  },
  async refundOrder(orderNo: string) {
    return (await http.post<Order>(`/orders/${orderNo}/refund`)).data
  },
  async tickets() {
    return (await http.get<Ticket[]>('/me/tickets')).data
  },
  async couponOffers(cinemaId?: number, cityCode?: string) {
    return (
      await http.get<CouponOffer[]>('/coupons/offers', { params: { cinemaId, cityCode } })
    ).data
  },
  async claimCoupon(templateId: number) {
    return (await http.post<CouponClaim>(`/coupons/${templateId}/claims`)).data
  },
  async myCoupons() {
    return (await http.get<MyCoupon[]>('/me/coupons')).data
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
  async adminOrder(cinemaId: number, orderNo: string) {
    return (
      await http.get<AdminOrder>(`/admin/cinemas/${cinemaId}/orders/${orderNo}`)
    ).data
  },
  async adminScreenings(cinemaId: number, date?: string) {
    return (
      await http.get<AdminScreening[]>(`/admin/cinemas/${cinemaId}/screenings`, { params: { date } })
    ).data
  },
  async adminScreeningSeats(cinemaId: number, screeningId: number) {
    return (
      await http.get<AdminScreeningSeats>(
        `/admin/cinemas/${cinemaId}/screenings/${screeningId}/seats`,
      )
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
  async updateScreening(
    cinemaId: number,
    screeningId: number,
    payload: {
      movieId: number
      hallId: number
      startsAt: string
      basePrice: number
      language?: string
      format?: string
    },
  ) {
    return (
      await http.put<AdminScreening>(
        `/admin/cinemas/${cinemaId}/screenings/${screeningId}`,
        payload,
      )
    ).data
  },
  async adminHalls(cinemaId: number) {
    return (await http.get<AdminHall[]>(`/admin/cinemas/${cinemaId}/halls`)).data
  },
  async createHall(cinemaId: number, payload: HallPayload) {
    return (await http.post<AdminHall>(`/admin/cinemas/${cinemaId}/halls`, payload)).data
  },
  async updateHall(cinemaId: number, hallId: number, payload: HallPayload) {
    return (
      await http.put<AdminHall>(`/admin/cinemas/${cinemaId}/halls/${hallId}`, payload)
    ).data
  },
  async adminReviews(cinemaId: number, movieId?: number) {
    return (
      await http.get<AdminReview[]>(`/admin/cinemas/${cinemaId}/reviews`, {
        params: { movieId },
      })
    ).data
  },
  async updateReviewStatus(cinemaId: number, reviewId: number, status: string) {
    await http.post(`/admin/cinemas/${cinemaId}/reviews/${reviewId}/status`, { status })
  },
  async adminStatistics(cinemaId: number, from: string, to: string) {
    return (
      await http.get<AdminStatistics>(`/admin/cinemas/${cinemaId}/statistics`, {
        params: { from, to },
      })
    ).data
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
  async checkinOrder(orderNo: string, cinemaId: number) {
    return (
      await http.post<CheckinResult>('/checkins/order', { orderNo, cinemaId })
    ).data
  },
}
