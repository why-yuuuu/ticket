// Requires a running backend plus operator credentials:
//   $env:OPS_PHONE = "<local operator phone>"
//   $env:OPS_PASSWORD = (local operator password)
//   $env:CINEMA_ID = "1"
//   node scripts/verify-coupon-concurrency.mjs

const baseUrl = (process.env.API_BASE_URL || 'http://localhost:8080/api/v1').replace(/\/$/, '');
const opsPhone = process.env.OPS_PHONE;
const opsPassword = process.env.OPS_PASSWORD;
const cinemaId = Number(process.env.CINEMA_ID || 1);
const stock = Number(process.env.COUPON_STOCK || 5);

if (!opsPhone || !opsPassword) {
  throw new Error('Set OPS_PHONE and OPS_PASSWORD to a local CINEMA_ADMIN account.');
}
if (!Number.isInteger(stock) || stock < 2) {
  throw new Error('COUPON_STOCK must be an integer of at least 2.');
}

async function request(path, options = {}) {
  const response = await fetch(baseUrl + path, {
    ...options,
    headers: {
      'Content-Type': 'application/json',
      ...(options.token ? { Authorization: `Bearer ${options.token}` } : {}),
      ...options.headers,
    },
  });
  const text = await response.text();
  const body = text ? JSON.parse(text) : null;
  return { status: response.status, body };
}

function localDateTime(offsetMs) {
  const date = new Date(Date.now() + offsetMs);
  const pad = (value) => String(value).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    + `T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

function randomPhone() {
  return '13' + String(Math.floor(100000000 + Math.random() * 900000000));
}

function assert(condition, message) {
  if (!condition) {
    throw new Error(message);
  }
}

const login = await request('/auth/login', {
  method: 'POST',
  body: JSON.stringify({ phone: opsPhone, password: opsPassword }),
});
assert(login.status === 200, `Operator login failed: ${login.status} ${JSON.stringify(login.body)}`);
assert(login.body.user.roles.includes('CINEMA_ADMIN'), 'The operator account lacks CINEMA_ADMIN.');
const opsToken = login.body.token;

const suffix = Date.now().toString(36);
const created = await request(`/admin/cinemas/${cinemaId}/coupons`, {
  method: 'POST',
  token: opsToken,
  body: JSON.stringify({
    name: `并发验收券-${suffix}`,
    discountAmount: 500,
    minSpend: 1000,
    totalStock: stock,
    startsAt: localDateTime(-60_000),
    endsAt: localDateTime(24 * 60 * 60 * 1000),
  }),
});
assert(created.status === 200, `Coupon creation failed: ${created.status} ${JSON.stringify(created.body)}`);
const couponId = created.body.id;

async function registerUser() {
  const response = await request('/auth/register', {
    method: 'POST',
    body: JSON.stringify({
      phone: randomPhone(),
      password: `Tmp-${crypto.randomUUID()}`,
      nickname: `并发验收${suffix.slice(-4)}`,
    }),
  });
  assert(response.status === 200, `Registration failed: ${response.status} ${JSON.stringify(response.body)}`);
  return response.body.token;
}

const duplicateToken = await registerUser();
const duplicateAttempts = await Promise.all([
  request(`/coupons/${couponId}/claims`, { method: 'POST', token: duplicateToken }),
  request(`/coupons/${couponId}/claims`, { method: 'POST', token: duplicateToken }),
]);
const duplicateSuccesses = duplicateAttempts.filter((item) => item.status === 200).length;
const duplicateRejections = duplicateAttempts.filter(
  (item) => item.status === 409 && item.body.code === 'COUPON_ALREADY_CLAIMED',
).length;
assert(duplicateSuccesses === 1, `Concurrent duplicate claims succeeded ${duplicateSuccesses} times.`);
assert(duplicateRejections === 1, 'Concurrent duplicate claim was not rejected exactly once.');

const remainingAfterDuplicate = stock - 1;
const contenderTokens = await Promise.all(
  Array.from({ length: remainingAfterDuplicate + 4 }, registerUser),
);
const attempts = await Promise.all(
  contenderTokens.map((token) => request(`/coupons/${couponId}/claims`, { method: 'POST', token })),
);
const successCount = attempts.filter((item) => item.status === 200).length;
const soldOutCount = attempts.filter(
  (item) => item.status === 409 && item.body.code === 'COUPON_SOLD_OUT',
).length;
assert(successCount === remainingAfterDuplicate,
  `Expected ${remainingAfterDuplicate} successful claims, received ${successCount}.`);
assert(soldOutCount === attempts.length - remainingAfterDuplicate,
  `Expected ${attempts.length - remainingAfterDuplicate} sold-out responses, received ${soldOutCount}.`);

const templates = await request(`/admin/cinemas/${cinemaId}/coupons`, { token: opsToken });
assert(templates.status === 200, `Coupon list failed: ${templates.status}`);
const template = templates.body.find((item) => item.id === couponId);
assert(template, 'Created coupon is missing from the operator list.');
assert(template.remainingStock === 0, `Remaining stock is ${template.remainingStock}, expected 0.`);

const summary = {
  category: 'COUPON_CONCURRENCY_VERIFIED',
  couponId,
  totalStock: stock,
  uniqueUserSuccesses: successCount,
  duplicateUserSuccesses: duplicateSuccesses,
  soldOutResponses: soldOutCount,
  remainingStock: template.remainingStock,
};
console.log(JSON.stringify(summary, null, 2));
