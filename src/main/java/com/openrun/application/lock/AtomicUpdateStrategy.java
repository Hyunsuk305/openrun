package com.openrun.application.lock;

import com.openrun.application.service.ApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 조건부 UPDATE (원자적 UPDATE).
 * 애플리케이션에서 락을 따로 잡지 않고,
 * "자리가 있을 때만 +1"을 UPDATE 한 번으로 DB에 맡김.
 * 재시도도 없음: UPDATE 결과가 0건이면 바로 마감 처리.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "openrun.lock", havingValue = "atomic")
public class AtomicUpdateStrategy implements ApplyStrategy {

    private final ApplicationService applicationService;

    @Override
    public Long apply(Long eventId, Long userId) {
        return applicationService.applyWithAtomicUpdate(eventId, userId);
    }
}
