// 오픈런 7편: k6 선착순 스파이크 테스트
//
// 사용자 USERS명(기본 1000명)이 ARRIVAL_SECONDS초(기본 1초) 동안 고르게 몰려와서
// 한 번씩 신청 버튼을 누르는 상황.
// 실행할 때마다 정원 CAPACITY명(기본 100명)짜리 새 이벤트를 만들고 그 이벤트에 신청함.
//
// 실행 (Git Bash, 프로젝트 루트에서, Windows에 설치한 k6):
//   k6 run -e LOCK=pessimistic k6/apply-spike.js
//
// 환경 변수
//   BASE_URL         서버 주소 (기본: http://localhost:8081)
//                    Docker로 k6를 돌릴 때는 http://host.docker.internal:8081
//   USERS            요청 수 (기본 1000, k6/seed-users.sql로 만든 사용자 수 이하)
//   CAPACITY         정원 (기본 100)
//   ARRIVAL_SECONDS  USERS명이 몇 초에 걸쳐 들어올지 (기본 1)
//                    0으로 주면 예전처럼 USERS명이 "같은 순간"에 한꺼번에 출발
//   LOCK             결과 출력용 이름 (서버의 openrun.lock 값과 맞춰 적기)

import http from 'k6/http';
import exec from 'k6/execution';
import { Counter } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8081';
const USERS = Number(__ENV.USERS || 1000);
const CAPACITY = Number(__ENV.CAPACITY || 100);
const LOCK = __ENV.LOCK || 'unknown';
const ARRIVAL_SECONDS = Number(__ENV.ARRIVAL_SECONDS || 1);

const created = new Counter('apply_201_created');
const soldOut = new Counter('apply_410_sold_out');
const conflict = new Counter('apply_409_conflict');
const unavailable = new Counter('apply_503_unavailable');
const others = new Counter('apply_other_status');

// ARRIVAL_SECONDS > 0 : 초당 일정한 속도로 USERS명이 들어옴 (현실에 가까움)
// ARRIVAL_SECONDS = 0 : USERS명이 같은 순간에 한꺼번에 출발 (연결 폭주 재현용)
const scenario = ARRIVAL_SECONDS > 0
  ? {
      executor: 'constant-arrival-rate',
      rate: USERS,
      timeUnit: `${ARRIVAL_SECONDS}s`,
      duration: `${ARRIVAL_SECONDS}s`,
      preAllocatedVUs: USERS,
      maxVUs: USERS,
    }
  : {
      executor: 'per-vu-iterations',
      vus: USERS,
      iterations: 1,
      maxDuration: '2m',
    };

export const options = {
  scenarios: {
    spike: scenario,
  },
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
  thresholds: {
    // 신청 요청만 따로 응답 시간을 보기 위한 설정 (조건 자체는 항상 통과)
    'http_req_duration{name:apply}': ['max>=0'],
  },
};

// 테스트 시작 전에 1번: 새 이벤트 만들기
export function setup() {
  const openAt = new Date(Date.now() - 60 * 60 * 1000).toISOString().slice(0, 19); // 1시간 전 오픈
  const res = http.post(
    `${BASE_URL}/api/events`,
    JSON.stringify({ title: `k6-${LOCK}-${Date.now()}`, capacity: CAPACITY, openAt }),
    { headers: { 'Content-Type': 'application/json' }, tags: { name: 'setup' } },
  );
  if (res.status !== 201) {
    throw new Error(`이벤트 생성 실패: ${res.status} ${res.body}`);
  }
  return { eventId: res.json('id') };
}

// 가상 사용자마다 1번: 신청
export default function (data) {
  // 요청마다 서로 다른 사용자 id (1 ~ USERS)
  const userId = exec.scenario.iterationInTest + 1;
  if (userId > USERS) return;   // 1000명을 넘는 추가 요청은 보내지 않음
  const res = http.post(
    `${BASE_URL}/api/events/${data.eventId}/applications`,
    null,
    { headers: { 'X-User-Id': String(userId) }, tags: { name: 'apply' } },
  );

  switch (res.status) {
    case 201: created.add(1); break;
    case 410: soldOut.add(1); break;
    case 409: conflict.add(1); break;
    case 503: unavailable.add(1); break;
    default: others.add(1);
  }
}

// 테스트 끝난 뒤 1번: 남은 자리 확인
export function teardown(data) {
  const res = http.get(`${BASE_URL}/api/events/${data.eventId}`, { tags: { name: 'teardown' } });
  const remaining = res.json('remaining');
  console.log(
    `[결과] lock=${LOCK} 도착=${ARRIVAL_SECONDS}초 eventId=${data.eventId} 정원=${CAPACITY} ` +
    `남은자리=${remaining} → appliedCount=${CAPACITY - remaining}`,
  );
}