export interface Movie {
  id: number
  title: string
  originalTitle?: string
  genre?: string
  genres?: string[]
  director?: string
  castMembers?: string
  posterUrl?: string
  backdropUrl?: string
  synopsis?: string
  durationMinutes: number
  releaseDate?: string
  rating?: number
  status: string
}

export interface Cinema {
  id: number
  name: string
  address: string
  cityCode: string
  longitude?: number
  latitude?: number
  phone?: string
  distanceKm?: number
}

export interface Screening {
  id: number
  movieId: number
  cinemaId: number
  hallId: number
  startsAt: string
  endsAt: string
  language: string
  format: string
  basePrice: number
  status: string
}

export interface Seat {
  id: number
  row: number
  column: number
  label: string
  price: number
  status: 'AVAILABLE' | 'HELD' | 'SOLD' | 'DISABLED'
  version: number
}

export interface SeatMap {
  screeningId: number
  hallId: number
  seats: Seat[]
}

export interface User {
  id: number
  phone: string
  nickname: string
  roles: string[]
}

export interface AuthResult {
  token: string
  user: User
}

export interface AuthCapabilities {
  demoLoginEnabled: boolean
}

export interface RegisterCinema {
  id: number
  cityCode: string
  name: string
  address: string
  claimed: boolean
}

export interface HoldResult {
  holdToken: string
  screeningId: number
  seatIds: number[]
  expiresAt: string
  totalAmount: number
}

export interface OrderItem {
  seatLabel: string
  unitPrice: number
}

export interface Order {
  orderNo: string
  screeningId: number
  status: string
  originalAmount: number
  discountAmount: number
  totalAmount: number
  couponClaimId?: number
  expiresAt: string
  contactName: string
  contactPhone: string
  items: OrderItem[]
  refundedAt?: string
}

export interface Payment {
  providerTradeNo: string
  status: string
  tickets: {
    ticketNo: string
    pickupCode: string
    status: string
    screeningId: number
    seatLabel?: string
    movieId?: number
    movieTitle?: string
    cinemaId?: number
    cinemaName?: string
    startsAt?: string
    format?: string
  }[]
}

export interface Ticket {
  ticketNo: string
  pickupCode: string
  status: 'ISSUED' | 'USED' | 'VOID'
  screeningId: number
  seatLabel?: string
  movieId?: number
  movieTitle?: string
  cinemaId?: number
  cinemaName?: string
  startsAt?: string
  format?: string
  issuedAt: string
}

export interface Dashboard {
  cinemaId: number
  date: string
  screeningCount: number
  soldSeatCount: number
  revenueAmount: number
  metrics: {
    pendingPickupCount: number
    pendingPaymentCount: number
    expiredPaymentCount: number
    occupancyRate: number
  }
}

export interface AdminOrder {
  orderNo: string
  screeningId: number
  status: string
  originalAmount: number
  discountAmount: number
  totalAmount: number
  contactName: string
  contactPhone: string
  seats: string[]
  movieTitle?: string
  startsAt?: string
  paidAt?: string
  createdAt?: string
}

export interface AdminScreening {
  id: number
  movieId: number
  movieTitle: string
  hallId: number
  hallName: string
  startsAt: string
  endsAt: string
  language: string
  format: string
  basePrice: number
  status: string
  seatCount: number
  soldCount: number
  availableCount: number
  occupancyRate: number
}

export interface AdminScreeningSeats {
  screeningId: number
  movieTitle: string
  startsAt: string
  seats: {
    id: number
    row: number
    column: number
    label: string
    price: number
    status: 'AVAILABLE' | 'HELD' | 'SOLD' | 'DISABLED'
  }[]
}

export interface AdminCheckin {
  ticketNo: string
  movieTitle: string
  seatLabel: string
  operatorName: string
  checkedAt: string
}

export interface AdminHall {
  id: number
  name: string
  seatRows: number
  seatColumns: number
  screenType: string
  seatCount: number
}

export interface AdminReview {
  id: number
  movieTitle: string
  rating: number
  content: string
  status: 'ACTIVE' | 'HIDDEN'
  createdAt: string
}

export interface AdminStatistics {
  from: string
  to: string
  revenueAmount: number
  ticketCount: number
  daily: { date: string; revenueAmount: number }[]
  movies: { title: string; revenueAmount: number }[]
  halls: {
    hallName: string
    soldCount: number
    capacity: number
    occupancyRate: number
  }[]
}

export interface CheckinResult {
  ticketNo: string
  status: string
  checkedAt: string
}

export interface RecommendationResult {
  algorithmVersion: string
  reason: string
  movies: Movie[]
}

export interface CouponOffer {
  id: number
  cinemaId: number
  cinemaName: string
  name: string
  discountAmount: number
  minSpend: number
  remainingStock: number
  endsAt: string
}

export interface CouponClaim {
  claimId: number
  templateId: number
  cinemaId: number
  name: string
  discountAmount: number
  minSpend: number
  status: 'AVAILABLE' | 'LOCKED' | 'USED' | 'EXPIRED'
  endsAt: string
}

export interface MyCoupon {
  claimId: number
  templateId: number
  cinemaId: number
  name: string
  cinemaName: string
  discountAmount: number
  minSpend: number
  status: 'AVAILABLE' | 'LOCKED' | 'USED' | 'EXPIRED'
  endsAt: string
}

export interface CouponTemplate {
  id: number
  name: string
  discountAmount: number
  minSpend: number
  totalStock: number
  remainingStock: number
  startsAt: string
  endsAt: string
  status: string
}

export interface ReviewTicket {
  ticketNo: string
  movieId: number
  movieTitle: string
  cinemaName: string
  startsAt: string
}

export interface MovieReview {
  id: number
  movieId: number
  cinemaId: number
  movieTitle: string
  cinemaName: string
  nickname: string
  rating: number
  content: string
  createdAt: string
  ticketNo?: string
}

export interface ReviewAggregate {
  total: number
  average: number
  oneStar: number
  twoStar: number
  threeStar: number
  fourStar: number
  fiveStar: number
}

export interface ReviewPage {
  items: MovieReview[]
  total: number
  page: number
  size: number
  aggregate: ReviewAggregate
}
