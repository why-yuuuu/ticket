// Requires a backend started with .\scripts\run-backend.ps1 -Demo.
// Exercises the operator write paths without creating tickets or payments.

const baseUrl = (process.env.API_BASE_URL || 'http://localhost:8080/api/v1')
  .replace(/\/$/, '')
const adminPhone = '13800000002'
const cinemaId = Number(process.env.CINEMA_ID || 1)

function assert(condition, message) {
  if (!condition) {
    throw new Error(message)
  }
}

async function request(path, options = {}) {
  const response = await fetch(baseUrl + path, {
    method: options.method || 'GET',
    headers: {
      'Content-Type': 'application/json',
      ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
    },
    body: options.body ? JSON.stringify(options.body) : undefined,
  })
  const text = await response.text()
  return {
    status: response.status,
    body: text ? JSON.parse(text) : null,
  }
}

function localDate(offsetDays = 0) {
  const date = new Date(Date.now() + offsetDays * 86400000)
  const pad = (value) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

const login = await request('/auth/demo-login', {
  method: 'POST',
  body: { phone: adminPhone },
})
assert(login.status === 200, `Demo operator login failed: ${login.status}`)
assert(login.body.user.roles.includes('CINEMA_ADMIN'), 'Demo account is not an operator.')
const token = login.body.token

const suffix = Date.now().toString(36)
const movie = await request('/admin/movies', {
  method: 'POST',
  token,
  body: {
    title: `验收影片-${suffix}`,
    originalTitle: `Workflow ${suffix}`,
    synopsis: '运营工作流自动验收影片，不参与真实展示。',
    durationMinutes: 105,
    releaseDate: localDate(),
    genre: '测试,剧情',
    director: '验收导演',
    cast: '验收演员',
    posterUrl: '',
    backdropUrl: '',
  },
})
assert(movie.status === 200, `Movie creation failed: ${movie.status} ${JSON.stringify(movie.body)}`)

const updatedMovie = await request(`/admin/movies/${movie.body.id}`, {
  method: 'PUT',
  token,
  body: {
    title: movie.body.title,
    originalTitle: movie.body.originalTitle,
    synopsis: '编辑后的影片简介。',
    durationMinutes: 106,
    releaseDate: localDate(),
    genre: '测试',
    director: '验收导演',
    cast: '验收演员',
    posterUrl: '',
    backdropUrl: '',
  },
})
assert(updatedMovie.status === 200, 'Movie edit failed.')
assert(updatedMovie.body.durationMinutes === 106, 'Movie edit was not persisted.')

const offlineMovie = await request(`/admin/movies/${movie.body.id}/status`, {
  method: 'POST',
  token,
  body: { status: 'OFFLINE' },
})
assert(offlineMovie.status === 200 && offlineMovie.body.status === 'OFFLINE', 'Movie offline failed.')

const hallName = `验收厅-${suffix}`
const hall = await request(`/admin/cinemas/${cinemaId}/halls`, {
  method: 'POST',
  token,
  body: {
    name: hallName,
    seatRows: 5,
    seatColumns: 8,
    screenType: 'STANDARD',
  },
})
assert(hall.status === 200, `Hall creation failed: ${hall.status} ${JSON.stringify(hall.body)}`)
assert(hall.body.seatCount === 40, 'Hall seat template count is incorrect.')

const renamedHall = await request(`/admin/cinemas/${cinemaId}/halls/${hall.body.id}`, {
  method: 'PUT',
  token,
  body: {
    name: `${hallName}-改`,
    seatRows: 5,
    seatColumns: 8,
    screenType: 'STANDARD',
  },
})
assert(renamedHall.status === 200, 'Hall rename failed.')

const offlineScheduling = await request(`/admin/cinemas/${cinemaId}/screenings`, {
  method: 'POST',
  token,
  body: {
    movieId: movie.body.id,
    hallId: hall.body.id,
    startsAt: `${localDate(1)}T19:30:00`,
    basePrice: 4200,
    language: '国语',
    format: '2D',
  },
})
assert(
  offlineScheduling.status === 409 && offlineScheduling.body.code === 'MOVIE_OFFLINE',
  'Offline movie should be rejected before scheduling.',
)

const onlineMovie = await request(`/admin/movies/${movie.body.id}/status`, {
  method: 'POST',
  token,
  body: { status: 'SHOWING' },
})
assert(onlineMovie.status === 200, 'Movie restore failed.')

const screening = await request(`/admin/cinemas/${cinemaId}/screenings`, {
  method: 'POST',
  token,
  body: {
    movieId: movie.body.id,
    hallId: hall.body.id,
    startsAt: `${localDate(1)}T19:30:00`,
    basePrice: 4200,
    language: '国语',
    format: '2D',
  },
})
assert(screening.status === 200, `Screening creation failed: ${screening.status} ${JSON.stringify(screening.body)}`)
assert(screening.body.seatCount === 40, 'Screening snapshot does not match the hall template.')

const editedScreening = await request(
  `/admin/cinemas/${cinemaId}/screenings/${screening.body.id}`,
  {
    method: 'PUT',
    token,
    body: {
      movieId: movie.body.id,
      hallId: hall.body.id,
      startsAt: `${localDate(1)}T20:10:00`,
      basePrice: 4600,
      language: '英语',
      format: 'IMAX',
    },
  },
)
assert(editedScreening.status === 200, 'Unsold screening edit failed.')
assert(editedScreening.body.language === '英语', 'Screening language was not updated.')
assert(editedScreening.body.endsAt === editedScreening.body.startsAt.slice(0, 11) + '21:56',
  'Screening end time was not recalculated.')

const closed = await request(
  `/admin/cinemas/${cinemaId}/screenings/${screening.body.id}/close`,
  { method: 'POST', token },
)
assert(closed.status === 200, 'Unsold screening close failed.')

const layoutChange = await request(`/admin/cinemas/${cinemaId}/halls/${hall.body.id}`, {
  method: 'PUT',
  token,
  body: {
    name: renamedHall.body.name,
    seatRows: 6,
    seatColumns: 8,
    screenType: 'STANDARD',
  },
})
assert(
  layoutChange.status === 409 && layoutChange.body.code === 'HALL_LAYOUT_IN_USE',
  'Hall layout change should be rejected after a seat snapshot exists.',
)

const dashboard = await request(
  `/admin/cinemas/${cinemaId}/dashboard?date=${localDate()}`,
  { token },
)
assert(dashboard.status === 200, 'Dashboard request failed.')
const statistics = await request(
  `/admin/cinemas/${cinemaId}/statistics?from=${localDate(-6)}&to=${localDate()}`,
  { token },
)
assert(statistics.status === 200, 'Statistics request failed.')
const reviews = await request(`/admin/cinemas/${cinemaId}/reviews`, { token })
assert(reviews.status === 200 && Array.isArray(reviews.body), 'Review moderation list failed.')

console.log(JSON.stringify({
  movieId: movie.body.id,
  hallId: hall.body.id,
  screeningId: screening.body.id,
  checks: [
    'movie create/edit/offline/restore',
    'hall create/rename',
    'offline movie scheduling rejected',
    'screening create/edit/close',
    'hall layout locked after snapshot',
    'dashboard/statistics/reviews',
  ],
}, null, 2))
