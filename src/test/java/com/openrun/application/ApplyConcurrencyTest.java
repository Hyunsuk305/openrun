package com.openrun.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.openrun.application.lock.ApplyStrategy;
import com.openrun.application.lock.OptimisticLockStrategy;
import com.openrun.application.repository.ApplicationRepository;
import com.openrun.event.domain.Event;
import com.openrun.event.repository.EventRepository;
import com.openrun.user.domain.User;
import com.openrun.user.repository.UserRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.AopProxyUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 선착순 동시성 테스트.
 *
 * openrun.lock=none(기본값)에서는 이 테스트가 "실패하는 것이 정상"입니다. → 2편 글감
 * 다른 방식을 테스트하려면 아래처럼 실행하세요.
 *   ./gradlew cleanTest test --tests "*ApplyConcurrencyTest" -Dopenrun.lock=pessimistic
 *   ./gradlew cleanTest test --tests "*ApplyConcurrencyTest" -Dopenrun.lock=optimistic
 *   ./gradlew cleanTest test --tests "*ApplyConcurrencyTest" -Dopenrun.lock=atomic
 *   ./gradlew cleanTest test --tests "*ApplyConcurrencyTest" -Dopenrun.lock=redis        (Redis 컨테이너 필요)
 *   ./gradlew cleanTest test --tests "*ApplyConcurrencyTest" -Dopenrun.lock=redis-wrong  (일부러 틀린 순서)
 *   ./gradlew cleanTest test --tests "*ApplyConcurrencyTest" -Dopenrun.lock=redis-wrong -Dopenrun.experiment.unlock-commit-gap-ms=50
 *
 * 실행 전: docker compose up -d 로 PostgreSQL을 띄워 두어야 합니다.
 */
@SpringBootTest
@ActiveProfiles("test")
class ApplyConcurrencyTest {

    private static final int CAPACITY = 100;
    private static final int REQUESTS = 200;
    private static final int THREAD_POOL_SIZE = 32;

    @Autowired ApplyStrategy applyStrategy;
    @Autowired EventRepository eventRepository;
    @Autowired UserRepository userRepository;
    @Autowired ApplicationRepository applicationRepository;

    private Long eventId;
    private final List<Long> userIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        applicationRepository.deleteAllInBatch();
        eventRepository.deleteAllInBatch();
        userRepository.deleteAllInBatch();
        userIds.clear();
        if (applyStrategy instanceof OptimisticLockStrategy optimistic) {
            optimistic.resetRetryCount();
        }

        Event event = new Event("동시성 테스트 이벤트", CAPACITY,
                LocalDateTime.now().minusMinutes(1), LocalDateTime.now().plusHours(1));
        eventId = eventRepository.save(event).getId();

        List<User> users = new ArrayList<>();
        for (int i = 1; i <= REQUESTS; i++) {
            users.add(new User("user" + i + "@test.com", "user" + i));
        }
        userRepository.saveAll(users).forEach(u -> userIds.add(u.getId()));
    }

    @Test
    void 동시에_200명이_신청하면_정원_100명만_성공한다() throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(THREAD_POOL_SIZE);
        CountDownLatch start = new CountDownLatch(1);   // 모든 스레드를 한꺼번에 출발시키기 위한 신호
        CountDownLatch done = new CountDownLatch(REQUESTS);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger fail = new AtomicInteger();

        long begin = System.currentTimeMillis();
        for (Long userId : userIds) {
            pool.submit(() -> {
                try {
                    start.await();
                    applyStrategy.apply(eventId, userId);
                    success.incrementAndGet();
                } catch (Exception e) {
                    fail.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        done.await(60, TimeUnit.SECONDS);
        long elapsed = System.currentTimeMillis() - begin;
        pool.shutdown();

        Event event = eventRepository.findById(eventId).orElseThrow();
        long savedApplications = applicationRepository.countByEventId(eventId);
        String retries = (applyStrategy instanceof OptimisticLockStrategy optimistic)
                ? String.valueOf(optimistic.getRetryCount())
                : "-";

        System.out.printf("""

                ===== 동시성 테스트 결과 (%s) =====
                요청 수            : %d
                성공 응답          : %d
                실패 응답          : %d
                event.appliedCount : %d
                실제 신청 row 수   : %d  (정원 %d)
                재시도 횟수        : %s
                걸린 시간          : %d ms
                ====================================
                %n""",
                AopProxyUtils.ultimateTargetClass(applyStrategy).getSimpleName(),
                REQUESTS, success.get(), fail.get(),
                event.getAppliedCount(), savedApplications, CAPACITY, retries, elapsed);

        assertThat(savedApplications).isEqualTo(CAPACITY);
        assertThat(event.getAppliedCount()).isEqualTo(CAPACITY);
    }
}
