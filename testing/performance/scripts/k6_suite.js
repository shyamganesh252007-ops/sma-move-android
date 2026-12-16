import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '15s', target: 10 },
    { duration: '20s', target: 25 },
    { duration: '20s', target: 50 },
    { duration: '10s', target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.02'],
    http_req_duration: ['p(95)<3000'],
  },
};

const BASE = __ENV.SMA_MOVE_API_BASE || 'http://localhost/sma-move-backend/api';

export default function () {
  const res = http.get(`${BASE}/health.php`);
  check(res, { 'status is 200': (r) => r.status === 200 });
  sleep(0.5);
}
