import http from 'k6/http';
import { check, sleep } from 'k6';
import { Counter } from 'k6/metrics';

/**
 * Local burst load test for Notification-API-Service -> Kafka -> Processor -> Channel-Worker -> Audit-Service.
 *
 * Usage:
 *   k6 run load-test/k6-burst-test.js
 *   k6 run -e BASE_URL=http://localhost:8080 -e RATE_LIMIT_MODE=burst load-test/k6-burst-test.js
 */
export const options = {
  scenarios: {
    ingest_burst: {
      executor: 'ramping-arrival-rate',
      startRate: 10,
      timeUnit: '1s',
      preAllocatedVUs: 20,
      maxVUs: 60,
      stages: [
        { target: 30, duration: '15s' },
        { target: 60, duration: '30s' },
        { target: 10, duration: '10s' },
      ],
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<250'],
    'http_req_failed{expected_response:true}': ['rate<0.02'],
  },
};

const acceptedCounter = new Counter('notifications_accepted');
const rateLimitedCounter = new Counter('notifications_rate_limited');

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const TENANT_ID = __ENV.TENANT_ID || '11111111-1111-1111-1111-111111111111';

export function setup() {
  const uniqueName = `k6-otp-${Date.now()}`;
  const res = http.post(
    `${BASE_URL}/api/v1/template`,
    JSON.stringify({
      name: uniqueName,
      variables: { name: 'name', code: 'code' },
      messageTemplate: 'Hi {name}, your verification code is {code}.',
    }),
    {
      headers: {
        'Content-Type': 'application/json',
        'x-tenant-id': TENANT_ID,
        'X-Correlation-ID': `k6-setup-${Date.now()}`,
      },
    }
  );

  check(res, {
    'setup template created (201)': (r) => r.status === 201,
  });

  const parsed = res.json();
  return { templateId: parsed && parsed.data ? parsed.data.id : null };
}

export default function (data) {
  if (!data || !data.templateId) {
    return;
  }

  // Spread across virtual users to measure pipeline throughput without hitting single-user 20 req/min cap;
  // pass -e SINGLE_USER=true to intentionally exercise HTTP 429 rate-limit behavior.
  const userId = __ENV.SINGLE_USER === 'true' ? 'k6-single-user' : `k6-user-${__VU}-${__ITER % 200}`;
  const correlationId = `k6-${__VU}-${__ITER}-${Date.now()}`;

  const res = http.post(
    `${BASE_URL}/api/v1/notification`,
    JSON.stringify({
      templateId: data.templateId,
      userId,
      recipient: `${userId}@example.com`,
      subject: 'Load Test OTP',
      notificationType: 'EMAIL',
      dynamicVariables: {
        name: 'Hardik',
        code: String(100000 + (__ITER % 900000)),
      },
    }),
    {
      headers: {
        'Content-Type': 'application/json',
        'x-tenant-id': TENANT_ID,
        'x-user-id': userId,
        'X-Correlation-ID': correlationId,
        'Idempotency-Key': `idem-${correlationId}`,
      },
    }
  );

  if (res.status === 200) {
    acceptedCounter.add(1);
  } else if (res.status === 429) {
    rateLimitedCounter.add(1);
  }

  check(res, {
    'status is 200 or 429': (r) => r.status === 200 || r.status === 429,
    'correlation header echoed': (r) => r.headers['X-Correlation-Id'] === correlationId || r.headers['X-Correlation-ID'] === correlationId,
  });

  sleep(0.05);
}
