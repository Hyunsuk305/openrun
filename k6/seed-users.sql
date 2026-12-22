-- k6 부하 테스트 준비: 개발 DB를 비우고 사용자 1000명(id 1~1000)을 만듦
-- ⚠️ 개발 DB(openrun)의 신청·이벤트·사용자 데이터가 모두 지워짐
-- 실행: docker exec -i openrun-postgres psql -U openrun -d openrun < k6/seed-users.sql

TRUNCATE applications, events, users RESTART IDENTITY CASCADE;

INSERT INTO users (email, nickname, created_at)
SELECT 'k6user' || g || '@test.com', 'k6user' || g, now()
FROM generate_series(1, 1000) AS g;

SELECT count(*) AS users FROM users;
