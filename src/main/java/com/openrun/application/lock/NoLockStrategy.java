package com.openrun.application.lock;

import com.openrun.application.service.ApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 락 없음. 동시 요청이 몰리면 정원 초과가 생기는 것을 재현하기 위한 기준점.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "openrun.lock", havingValue = "none", matchIfMissing = true)
public class NoLockStrategy implements ApplyStrategy {

    private final ApplicationService applicationService;

    @Override
    public Long apply(Long eventId, Long userId) {
        return applicationService.apply(eventId, userId);
    }
}
