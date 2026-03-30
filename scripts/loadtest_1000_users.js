import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { sleep } from 'k6';

export const options = {
  scenarios: {
    seckill_1000: {
      executor: 'per-vu-iterations',
      vus: 1000,
      iterations: 1,
      maxDuration: '120s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.05'],
    checks: ['rate>0.90'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://host.docker.internal:8080';

const registerFail = new Counter('register_fail_count');
const seckillSuccess = new Counter('seckill_success_count');
const seckillFail = new Counter('seckill_fail_count');
const seckillSoldOut = new Counter('seckill_soldout_count');
const seckillOtherBizFail = new Counter('seckill_other_biz_fail_count');
const seckillRequestError = new Counter('seckill_request_error_count');

function postJson(path, payload, headers = {}) {
  return http.post(`${BASE_URL}${path}`, JSON.stringify(payload), {
    headers: {
      'Content-Type': 'application/json',
      ...headers,
    },
  });
}

export function setup() {
  const adminLogin = postJson('/api/auth/login', {
    username: 'admin',
    password: 'admin123',
  });

  check(adminLogin, {
    'admin login 200': (r) => r.status === 200,
  });

  const adminData = adminLogin.json('data');
  const adminToken = adminData.token;

  const now = new Date();
  const start = new Date(now.getTime() - 12 * 60 * 60 * 1000).toISOString().slice(0, 19);
  const end = new Date(now.getTime() + 12 * 60 * 60 * 1000).toISOString().slice(0, 19);

  const createActivity = postJson(
    '/api/admin/activities',
    {
      title: 'k6-1000-concurrency',
      description: 'k6 load test',
      totalStock: 1000,
      startTime: start,
      endTime: end,
    },
    {
      Authorization: `Bearer ${adminToken}`,
    }
  );

  check(createActivity, {
    'create activity 200': (r) => r.status === 200,
  });

  const activityId = createActivity.json('data.id');

  const publishActivity = http.post(`${BASE_URL}/api/admin/activities/${activityId}/publish`, null, {
    headers: {
      Authorization: `Bearer ${adminToken}`,
    },
  });

  check(publishActivity, {
    'publish activity 200': (r) => r.status === 200,
  });

  return { activityId };
}

export default function (data) {
  const username = `k6_${__VU}_${Date.now()}`;
  const register = postJson('/api/auth/register', {
    username,
    password: '123456',
  });

  if (register.status !== 200 || !register.json('success')) {
    registerFail.add(1);
    return;
  }

  const token = register.json('data.token');
  const seckill = http.post(`${BASE_URL}/api/seckill/${data.activityId}/attempt`, null, {
    headers: {
      Authorization: `Bearer ${token}`,
    },
  });

  if (seckill.error || seckill.status === 0) {
    seckillFail.add(1);
    seckillRequestError.add(1);
    return;
  }

  if (seckill.status === 200 && seckill.json('success')) {
    seckillSuccess.add(1);
  } else {
    seckillFail.add(1);
    const msg = seckill.json('message') || '';
    if (msg.includes('Stock sold out')) {
      seckillSoldOut.add(1);
    } else {
      seckillOtherBizFail.add(1);
    }
  }

  check(seckill, {
    'seckill response status 200/400': (r) => r.status === 200 || r.status === 400,
  });

  sleep(0.01);
}

export function teardown(data) {
  const detail = http.get(`${BASE_URL}/api/activities/${data.activityId}`);
  check(detail, {
    'activity detail fetchable': (r) => r.status === 200,
  });
}
