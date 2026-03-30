import http from 'k6/http';
import { check } from 'k6';

export const options = {
  vus: 1000,
  duration: '20s',
  thresholds: {
    http_req_failed: ['rate<0.05'],
    http_req_duration: ['p(95)<1500'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const ACTIVITY_ID = __ENV.ACTIVITY_ID || '1';
const TOKEN = __ENV.TOKEN || '';

if (!TOKEN) {
  throw new Error('TOKEN env is required');
}

export default function () {
  const res = http.post(`${BASE_URL}/api/seckill/${ACTIVITY_ID}/attempt`, null, {
    headers: {
      Authorization: `Bearer ${TOKEN}`,
    },
  });

  check(res, {
    'status is 200 or 400': (r) => r.status === 200 || r.status === 400,
  });
}
