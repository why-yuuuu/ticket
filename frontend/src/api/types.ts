export interface Movie {
  id: number
  title: string
  originalTitle?: string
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
  totalAmount: number
  expiresAt: string
  contactName: string
  contactPhone: string
  items: OrderItem[]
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
}

export interface AdminOrder {
  orderNo: string
  screeningId: number
  status: string
  totalAmount: number
  contactName: string
  seats: string[]
  paidAt?: string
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
