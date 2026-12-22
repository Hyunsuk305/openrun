# k6 부하 테스트 (7편)

사용자 1000명이 정원 100명짜리 이벤트에 **동시에** 신청하는 상황을 실제 HTTP 요청으로 재현합니다.

## 준비 (처음 한 번)

| 순서 | 할 일 | 명령어 |
|---|---|---|
| 1 | DB·Redis 띄우기 | `docker compose up -d` |
| 2 | 서버를 한 번 실행해서 테이블 만들기 | `./gradlew bootRun` 후 종료 |
| 3 | 사용자 1000명 만들기 (⚠️ 개발 DB 데이터 삭제) | `docker exec -i openrun-postgres psql -U openrun -d openrun < k6/seed-users.sql` |
| 4 | k6 이미지 받기 | `docker pull grafana/k6` |

## 방식별 실행

**터미널 1: 서버** (락 방식만 바꿔 가며 실행, SQL 로그는 꺼서 측정에 영향 없게)

```bash
./gradlew bootRun --args='--openrun.lock=pessimistic --logging.level.org.hibernate.SQL=info'
```

**터미널 2: k6**

```bash
docker run --rm -i -e LOCK=pessimistic grafana/k6 run - < k6/apply-spike.js
```

| openrun.lock | 비고 |
|---|---|
| pessimistic | |
| optimistic | |
| atomic | |
| redis | Redis 컨테이너 필요 |

방식마다 3번씩 실행합니다. 이벤트는 실행할 때마다 새로 만들어지므로 사용자 데이터를 다시 만들 필요는 없습니다.

## 볼 값

| 값 | 위치 |
|---|---|
| 신청 성공 / 마감 / 기타 | `apply_201_created`, `apply_410_sold_out`, `apply_503_unavailable`, `apply_other_status` |
| 응답 시간 (평균, p95, 최대) | `http_req_duration{name:apply}` |
| 전체 걸린 시간 | `iteration_duration` 또는 마지막 줄의 실행 시간 |
| 정원 정확도 | `[결과] ... appliedCount=` 로그 |

실제 신청 row 수 확인:

```bash
docker exec openrun-postgres psql -U openrun -d openrun -c "SELECT event_id, count(*) FROM applications GROUP BY event_id ORDER BY event_id;"
```
