package com.openrun.application.lock;

import com.openrun.application.service.ApplicationService;
import com.openrun.global.exception.BusinessException;
import com.openrun.global.exception.ErrorCode;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Redis 분산 락 (6편).
 * 이벤트마다 Redis에 "lock:event:{id}" 락을 걸고, 락을 잡은 요청만 신청을 처리함.
 * 서버가 여러 대여도 같은 Redis를 보므로 한 번에 한 요청만 들어감.
 *
 * 순서가 가장 중요함:
 *   ① 락 획득 → ② 트랜잭션 시작 → 신청 처리 → ③ 커밋 → ④ 락 해제
 * 이 클래스에는 @Transactional이 없고, ApplicationService.apply()가 자기 트랜잭션을 가짐.
 * 그래서 apply()가 끝나 돌아온 시점에는 이미 커밋이 끝나 있고, 그다음 finally에서 락을 풂.
 * (반대로 커밋 전에 락을 풀면 어떻게 되는지는 RedisLockWrongOrderStrategy 참고)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "openrun.lock", havingValue = "redis")
public class RedisLockStrategy implements ApplyStrategy {

    /** 락을 얻기 위해 최대 몇 초까지 기다릴지 */
    private static final long WAIT_SECONDS = 10;

    private final RedissonClient redissonClient;
    private final ApplicationService applicationService;

    @Override
    public Long apply(Long eventId, Long userId) {
        RLock lock = redissonClient.getLock("lock:event:" + eventId);

        boolean acquired;
        try {
            // leaseTime을 지정하지 않으면 Redisson watchdog이 처리하는 동안 락 만료 시간을 자동으로 늘려 줌
            acquired = lock.tryLock(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.LOCK_ACQUIRE_FAILED);
        }
        if (!acquired) {
            throw new BusinessException(ErrorCode.LOCK_ACQUIRE_FAILED);
        }

        try {
            return applicationService.apply(eventId, userId);   // ← 여기서 커밋까지 끝남
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();                                    // ← 커밋 뒤에 락 해제
            }
        }
    }
}
