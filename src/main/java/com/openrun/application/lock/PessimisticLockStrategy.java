package com.openrun.application.lock;

import com.openrun.application.service.ApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 비관적 락. "충돌이 날 거라고 비관적으로 보고" 조회 시점부터 row를 잠금.
 * 같은 이벤트에 대한 신청은 한 번에 하나씩 순서대로 처리됨.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "openrun.lock", havingValue = "pessimistic")
public class PessimisticLockStrategy implements ApplyStrategy {

    private final ApplicationService applicationService;

    @Override
    public Long apply(Long eventId, Long userId) {
        return applicationService.applyWithPessimisticLock(eventId, userId);
    }
}
