package com.openrun.application.lock;

import com.openrun.application.service.ApplicationService;
import com.openrun.global.exception.BusinessException;
import com.openrun.global.exception.ErrorCode;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * ⚠️ 일부러 틀리게 만든 Redis 락 (6편 실험용, 실제로 쓰면 안 됨).
 *
 * RedisLockStrategy와 코드가 거의 같지만 메서드에 @Transactional이 붙어 있음.
 * 그러면 순서가 이렇게 바뀜:
 *   ① 트랜잭션 시작 → ② 락 획득 → 신청 처리 → ③ 락 해제(finally) → ④ 커밋
 * 락이 풀린 ③과 커밋 ④ 사이에 다음 요청이 락을 잡고 들어오면,
 * 아직 커밋 안 된 앞 요청의 변경을 못 보고 옛날 값을 읽게 됨.
 *  - @Version이 있는 지금은: 커밋할 때 버전 충돌 → 자리가 남았는데도 실패
 *  - @Version이 없었다면: 2편처럼 정원 초과
 *
 * 실제로 돌려 보면 ③~④ 사이 틈이 너무 짧아서 문제가 잘 안 드러남.
 * openrun.experiment.unlock-commit-gap-ms 값을 주면 락 해제 뒤 커밋 전에 그만큼 일부러 기다려서
 * (로그 저장, 외부 API 호출, GC 멈춤 등으로 커밋이 늦어지는 상황을 흉내 냄) 문제를 드러나게 함.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "openrun.lock", havingValue = "redis-wrong")
public class RedisLockWrongOrderStrategy implements ApplyStrategy {

    private static final long WAIT_SECONDS = 10;

    private final RedissonClient redissonClient;
    private final ApplicationService applicationService;

    /** 락 해제 후 커밋 전까지 일부러 기다릴 시간(ms). 기본 0 */
    @Value("${openrun.experiment.unlock-commit-gap-ms:0}")
    private long unlockCommitGapMs;

    @Override
    @Transactional   // ← 이 한 줄 때문에 락 해제가 커밋보다 먼저 일어남
    public Long apply(Long eventId, Long userId) {
        RLock lock = redissonClient.getLock("lock:event:" + eventId);

        boolean acquired;
        try {
            acquired = lock.tryLock(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.LOCK_ACQUIRE_FAILED);
        }
        if (!acquired) {
            throw new BusinessException(ErrorCode.LOCK_ACQUIRE_FAILED);
        }

        try {
            return applicationService.apply(eventId, userId);   // 바깥 트랜잭션에 합류 → 아직 커밋 안 됨
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();                                    // 커밋 전에 락이 풀림
            }
            sleepBeforeCommit();                                  // 실험용: 해제~커밋 사이 틈 벌리기
        }
    }

    private void sleepBeforeCommit() {
        if (unlockCommitGapMs <= 0) {
            return;
        }
        try {
            Thread.sleep(unlockCommitGapMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
