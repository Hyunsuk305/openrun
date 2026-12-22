package com.openrun.application.lock;

import com.openrun.application.service.ApplicationService;
import com.openrun.global.exception.BusinessException;
import com.openrun.global.exception.ErrorCode;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;

/**
 * 낙관적 락. "충돌이 별로 안 날 거라고 낙관적으로 보고" 락 없이 진행한 뒤,
 * 커밋할 때 충돌이 확인되면 처음부터 다시 시도함.
 *
 * 재시도를 트랜잭션 "밖"에서 하는 이유:
 *  - 충돌이 난 트랜잭션은 이미 롤백 대상이라 그 안에서 다시 시도해도 계속 실패함
 *  - 기다리는(sleep) 동안 DB 커넥션을 붙잡고 있지 않기 위해
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "openrun.lock", havingValue = "optimistic")
public class OptimisticLockStrategy implements ApplyStrategy {

    private static final int MAX_ATTEMPTS = 100;
    private static final long MIN_BACKOFF_MS = 10;
    private static final long MAX_BACKOFF_MS = 30;

    private final ApplicationService applicationService;

    /** 테스트에서 재시도 횟수를 보기 위한 카운터 */
    private final AtomicLong retryCount = new AtomicLong();

    @Override
    public Long apply(Long eventId, Long userId) {
        for (int attempt = 1; ; attempt++) {
            try {
                return applicationService.applyWithOptimisticLock(eventId, userId);
            } catch (ObjectOptimisticLockingFailureException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw new BusinessException(ErrorCode.RETRY_EXHAUSTED);
                }
                retryCount.incrementAndGet();
                backoff();
            }
            // 정원 마감(SOLD_OUT), 중복 신청 등 BusinessException은 재시도하지 않고 그대로 실패
        }
    }

    /** 모든 요청이 같은 타이밍에 다시 부딪히지 않도록 대기 시간을 조금씩 다르게 줌 */
    private void backoff() {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(MIN_BACKOFF_MS, MAX_BACKOFF_MS + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.RETRY_EXHAUSTED);
        }
    }

    public long getRetryCount() {
        return retryCount.get();
    }

    public void resetRetryCount() {
        retryCount.set(0);
    }
}
