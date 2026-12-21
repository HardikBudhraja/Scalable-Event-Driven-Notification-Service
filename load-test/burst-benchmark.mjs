/**
 * Zero-dependency Node 20 burst benchmark against the live Notification-API-Service stack.
 * Measures real throughput, p50/p95/p99 ingestion latency, and verifies 429 rate-limiting.
 *
 * Usage:
 *   node load-test/burst-benchmark.mjs
 */

const BASE_URL = process.env.BASE_URL || 'http://localhost:8080';
const MAILPIT_URL = process.env.MAILPIT_URL || 'http://localhost:8025';
const TENANT_ID = '11111111-1111-1111-1111-111111111111';
const TOTAL_REQUESTS = Number(process.env.TOTAL_REQUESTS || 300);
const CONCURRENCY = Number(process.env.CONCURRENCY || 15);

function percentile(sorted, p) {
  if (!sorted.length) return 0;
  const idx = Math.min(sorted.length - 1, Math.ceil((p / 100) * sorted.length) - 1);
  return Number(sorted[idx].toFixed(2));
}

async function createTemplate() {
  const corr = `bench-setup-${Date.now()}`;
  const res = await fetch(`${BASE_URL}/api/v1/template`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-tenant-id': TENANT_ID,
      'X-Correlation-ID': corr,
    },
    body: JSON.stringify({
      name: `bench-otp-${Date.now()}`,
      variables: { name: 'name', code: 'code' },
      messageTemplate: 'Hi {name}, your benchmark OTP is {code}.',
    }),
  });
  if (res.status !== 201) {
    throw new Error(`Template setup failed with status ${res.status}: ${await res.text()}`);
  }
  const json = await res.json();
  return json.data.id;
}

async function runThroughputBurst(templateId) {
  const latencies = [];
  let okCount = 0;
  let rateLimitedCount = 0;
  let errorCount = 0;
  let cursor = 0;

  const startWall = performance.now();

  async function worker(workerId) {
    while (true) {
      const i = cursor++;
      if (i >= TOTAL_REQUESTS) break;
      const userId = `bench-user-${i}`;
      const corr = `bench-${workerId}-${i}-${Date.now()}`;
      const t0 = performance.now();
      try {
        const res = await fetch(`${BASE_URL}/api/v1/notification`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'x-tenant-id': TENANT_ID,
            'x-user-id': userId,
            'X-Correlation-ID': corr,
            'Idempotency-Key': `idem-${corr}`,
          },
          body: JSON.stringify({
            templateId,
            userId,
            recipient: `${userId}@example.com`,
            subject: 'Benchmark OTP',
            notificationType: 'EMAIL',
            dynamicVariables: { name: 'Hardik', code: String(100000 + i) },
          }),
        });
        const elapsed = performance.now() - t0;
        latencies.push(elapsed);
        if (res.status === 200) okCount++;
        else if (res.status === 429) rateLimitedCount++;
        else errorCount++;
      } catch {
        latencies.push(performance.now() - t0);
        errorCount++;
      }
    }
  }

  await Promise.all(Array.from({ length: CONCURRENCY }, (_, idx) => worker(idx + 1)));
  const totalMs = performance.now() - startWall;
  latencies.sort((a, b) => a - b);

  return {
    totalRequests: TOTAL_REQUESTS,
    concurrency: CONCURRENCY,
    ok200: okCount,
    rateLimited429: rateLimitedCount,
    errors: errorCount,
    durationSec: Number((totalMs / 1000).toFixed(2)),
    throughputReqPerSec: Number(((TOTAL_REQUESTS / totalMs) * 1000).toFixed(2)),
    p50Ms: percentile(latencies, 50),
    p95Ms: percentile(latencies, 95),
    p99Ms: percentile(latencies, 99),
  };
}

async function verifyRateLimit(templateId) {
  const singleUser = `rl-probe-${Date.now()}`;
  let allowed = 0;
  let throttled = 0;
  let retryAfterHeader = null;

  for (let i = 0; i < 25; i++) {
    const corr = `rl-${i}-${Date.now()}`;
    const res = await fetch(`${BASE_URL}/api/v1/notification`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-tenant-id': TENANT_ID,
        'x-user-id': singleUser,
        'X-Correlation-ID': corr,
      },
      body: JSON.stringify({
        templateId,
        userId: singleUser,
        recipient: `${singleUser}@example.com`,
        subject: 'RL Check',
        notificationType: 'EMAIL',
        dynamicVariables: { name: 'Hardik', code: '123456' },
      }),
    });
    if (res.status === 200) allowed++;
    else if (res.status === 429) {
      throttled++;
      retryAfterHeader = res.headers.get('retry-after');
    }
  }
  return { singleUserRequests: 25, allowed200: allowed, throttled429: throttled, retryAfterHeader };
}

async function main() {
  const templateId = await createTemplate();
  const burst = await runThroughputBurst(templateId);
  const rateLimitCheck = await verifyRateLimit(templateId);

  // Brief pause for async Kafka workers to deliver emails
  await new Promise((r) => setTimeout(r, 3000));
  const mailRes = await fetch(`${MAILPIT_URL}/api/v1/messages`);
  const mailJson = await mailRes.json();

  console.log(JSON.stringify({
    burstBenchmark: burst,
    rateLimitCheck,
    mailpitTotalDelivered: mailJson.total,
  }, null, 2));
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
