# 오픈런 (openrun-server)

몰려드는 요청 속에서도 정원을 정확히 지키는 **선착순 신청 서버**.
락이 없을 때 생기는 정원 초과를 직접 재현하고, 여러 방식으로 고쳐 보며 비교합니다.

## 기술 스택

Java 17 · Spring Boot 3.5 · Spring Data JPA · PostgreSQL 17 · Redis(예정) · Docker Compose · k6(예정)

## 실행 방법 (Windows 기준)

| 순서 | 할 일 | 명령어 |
|---|---|---|
| 1 | 환경 변수 파일 만들기 | `copy .env.example .env` 후 `DB_PASSWORD` 채우기 |
| 2 | DB 띄우기 (Docker Desktop 켜 둔 상태) | `docker compose up -d` |
| 3 | 서버 실행 | `gradlew.bat bootRun` 또는 IntelliJ에서 `OpenrunApplication` 실행 |
| 4 | 동시성 테스트 | `gradlew.bat test --tests "*ApplyConcurrencyTest"` |

> PostgreSQL 컨테이너는 PC에 설치된 PostgreSQL(5432)과 겹치지 않게 **5433** 포트를 씁니다.
> 테스트는 개발 DB와 분리된 `openrun_test` DB에서 돌아갑니다.

## API

| Method | URI | 설명 |
|---|---|---|
| POST | `/api/events` | 이벤트 생성 |
| GET | `/api/events` | 이벤트 목록 |
| GET | `/api/events/{id}` | 이벤트 상세·남은 자리 |
| POST | `/api/events/{id}/applications` | 선착순 신청 (헤더 `X-User-Id`) |
| DELETE | `/api/events/{id}/applications/me` | 신청 취소 (헤더 `X-User-Id`) |

| 상태 코드 | code | 의미 |
|---|---|---|
| 201 | - | 신청 성공 |
| 400 | NOT_OPENED / CLOSED | 신청 기간 아님 |
| 404 | EVENT_NOT_FOUND / USER_NOT_FOUND | 대상 없음 |
| 409 | ALREADY_APPLIED | 중복 신청 |
| 410 | SOLD_OUT | 정원 마감 |

## 락 방식 바꾸기

`application.yml`의 `openrun.lock` 값 또는 테스트 실행 옵션으로 바꿉니다.

```bash
gradlew.bat test --tests "*ApplyConcurrencyTest" -Dopenrun.lock=pessimistic
```

| openrun.lock | 구현체 | 상태 |
|---|---|---|
| none | NoLockStrategy | ✅ 구현 (정원 초과 재현용) |
| pessimistic | PessimisticLockStrategy | ✅ 3편 |
| optimistic | OptimisticLockStrategy | ✅ 4편 |
| (선택) atomic | 조건부 UPDATE | ✅ 5편 |
| redis | RedisLockStrategy | ⬜ 6편 |

## 비교 결과 (직접 측정 후 기입)

| 방식 | 정원 초과 건수                                | 평균 응답 시간    | 실패·재시도 비율                        |
|---|-----------------------------------------|-------------|----------------------------------|
| 락 없음 | 00건 초과 (200명 전원 성공, appliedCount 15~24) | 715~781 ms  | 0%                               |
| 비관적 락 | 0건                                      | 1283~1427 ms | 실패 50% (정원 마감, 정상)               |
| 낙관적 락 | 0건 | 1580~2336 ms     | 재시도 812~882회 (요청당 평균 약 4.1~4.4회) |
| 조건부 UPDATE | 0건 | 688~983 ms | 실패 50% (정원 마감, 정상), 재시도 없음 |
| Redis 분산 락 | 0건 | 2289~3341 ms | 실패 50% (정원 마감, 정상), 재시도 없음 |
| Redis 락 (틀린 순서, 틈 50ms) | 0건 | 2907 ms | **자리가 68개 남았는데 168건 실패** |

### k6 부하 테스트 (1000명이 1초 동안 도착, 정원 100명)

| 방식 | 정원 | 평균 | p95 | 성공한 100명 평균 |
|---|---|---|---|---|
| 비관적 락 | 100 | 875~935ms | 1.26~1.41s | 262~291ms |
| 낙관적 락 | 100 | 652~794ms | 0.96~1.09s | 392~435ms |
| 조건부 UPDATE | 100 | 284~293ms | 0.47~0.50s | 207~212ms |
| Redis 분산 락 | 100 | 2.54~2.75s | 4.45~4.91s | 451~467ms |


## velog 연재 「오픈런 개발기」

| 편 | 주제 | git tag | 글 |
|---|---|---|---|
| 0 | 기획 | - | |
| 1 | 프로젝트 세팅과 ERD | `v0.1-setup` | |
| 2 | 락 없이 만들었더니 정원이 넘쳤다 | `v0.2-no-lock` | |
| 3 | 비관적 락 | `v0.3-pessimistic` | |
| 4 | 낙관적 락과 재시도 | `v0.4-optimistic` | |
| 5 | (선택) UPDATE 한 줄로 해결하기 | `v0.5-atomic-update` | |
| 6 | Redis 분산 락과 트랜잭션 순서 함정 | `v0.6-redis` | |
| 7 | k6로 4가지 방식 비교하기 | `v0.7-loadtest` | |
| 8 | 회고 | `v1.0` | |
