package com.openrun.application.service;

import com.openrun.application.domain.Application;
import com.openrun.application.repository.ApplicationRepository;
import com.openrun.event.domain.Event;
import com.openrun.event.repository.EventRepository;
import com.openrun.global.exception.BusinessException;
import com.openrun.global.exception.ErrorCode;
import com.openrun.user.domain.User;
import com.openrun.user.repository.UserRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 트랜잭션 안에서 실제 신청을 처리하는 곳.
 * 락 방식에 따라 "이벤트를 어떻게 조회하느냐"만 다르고, 나머지 신청 순서는 doApply()로 같음.
 */
@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    /** 락 없음 (2편) */
    @Transactional
    public Long apply(Long eventId, Long userId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        return doApply(event, userId);
    }

    /**
     * 비관적 락 (3편).
     * 이벤트 row를 SELECT ... FOR UPDATE로 잡은 뒤 신청 처리.
     * 락은 이 메서드의 트랜잭션이 끝날 때(커밋/롤백) 풀림.
     */
    @Transactional
    public Long applyWithPessimisticLock(Long eventId, Long userId) {
        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        return doApply(event, userId);
    }

    /**
     * 낙관적 락 (4편).
     * 조회는 평소처럼 하고(락 없음), 커밋할 때 Event의 @Version으로 충돌을 검사.
     * 충돌하면 커밋 시점에 ObjectOptimisticLockingFailureException이 나고 트랜잭션 전체가 롤백됨.
     * 재시도는 여기서 하지 않고, 트랜잭션 밖(OptimisticLockStrategy)에서 함.
     */
    @Transactional
    public Long applyWithOptimisticLock(Long eventId, Long userId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        return doApply(event, userId);
    }

    /**
     * 조건부 UPDATE (5편).
     * 엔티티의 appliedCount를 읽어서 +1 하지 않고, DB에 "자리가 있으면 +1"을 한 번에 맡김.
     * 이 트랜잭션 안에서 신청 저장이 실패하면(중복 신청 등) UPDATE도 같이 롤백됨.
     */
    @Transactional
    public Long applyWithAtomicUpdate(Long eventId, Long userId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        event.validateOpen(LocalDateTime.now());

        if (applicationRepository.existsByUserIdAndEventId(userId, eventId)) {
            throw new BusinessException(ErrorCode.ALREADY_APPLIED);
        }

        // 남은 자리 확인 + 1을 DB에서 한 번에 처리
        int updated = eventRepository.increaseIfAvailable(eventId);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.SOLD_OUT);
        }

        // 위에서 읽은 event 객체의 appliedCount는 옛날 값이지만, 여기서는 FK(id)로만 쓰므로 괜찮음
        return applicationRepository.save(new Application(user, event)).getId();
    }

    private Long doApply(Event event, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        event.validateOpen(LocalDateTime.now());

        if (applicationRepository.existsByUserIdAndEventId(userId, event.getId())) {
            throw new BusinessException(ErrorCode.ALREADY_APPLIED);
        }

        // 1) 남은 자리 확인 후 +1  ← 락이 없으면 여러 요청이 같은 값을 읽어서 문제가 생김
        event.increase();

        // 2) 신청 내역 저장
        return applicationRepository.save(new Application(user, event)).getId();
    }

    @Transactional
    public void cancel(Long eventId, Long userId) {
        Application application = applicationRepository.findByUserIdAndEventId(userId, eventId)
                .orElseThrow(() -> new BusinessException(ErrorCode.APPLICATION_NOT_FOUND));
        application.getEvent().decrease();
        applicationRepository.delete(application);
    }
}
