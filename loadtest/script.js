import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081';
const COMMON_HEADERS = { 'X-Client-Source': 'k6' };

export const options = {
  stages: [
    { duration: '10s', target: 5 },  // ramp-up to 5 VUs
    { duration: '30s', target: 10 }, // steady load at 10 VUs
    { duration: '10s', target: 0 },  // ramp-down
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<500'],
  },
};

export default function () {
  // 1. GET all items (API 1 -> API 2 -> Postgres SELECT)
  const listRes = http.get(`${BASE_URL}/api/items`, { headers: COMMON_HEADERS });
  check(listRes, {
    'GET /api/items status is 200': (r) => r.status === 200,
    'GET /api/items has X-Trace-Id header': (r) => Boolean(r.headers['X-Trace-Id']),
    'GET /api/items traceId propagated to api2': (r) => {
      const body = r.json();
      return body && body.traceId && body.api2Response && body.traceId === body.api2Response.traceId;
    },
  });

  // 2. GET item by id (1..4 seeded in db/init.sql)
  const randomId = Math.floor(Math.random() * 4) + 1;
  const byIdRes = http.get(`${BASE_URL}/api/items/${randomId}`, { headers: COMMON_HEADERS });
  check(byIdRes, {
    'GET /api/items/{id} status is 200': (r) => r.status === 200,
    'GET /api/items/{id} traceId propagated': (r) => {
      const body = r.json();
      return body && body.traceId && body.api2Response && body.traceId === body.api2Response.traceId;
    },
  });

  // 3. Occasionally POST a new item (~20% of iterations)
  if (Math.random() < 0.2) {
    const payload = JSON.stringify({
      name: `LoadTest Item ${__VU}-${__ITER}`,
      category: 'LoadTest',
      price: Number((Math.random() * 100 + 10).toFixed(2)),
    });

    const createRes = http.post(`${BASE_URL}/api/items`, payload, {
      headers: { ...COMMON_HEADERS, 'Content-Type': 'application/json' },
    });

    check(createRes, {
      'POST /api/items status is 200': (r) => r.status === 200,
      'POST /api/items traceId propagated': (r) => {
        const body = r.json();
        return body && body.traceId && body.api2Response && body.traceId === body.api2Response.traceId;
      },
    });
  }

  sleep(0.5);
}
