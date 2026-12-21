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
 * 락은 여기서 걸지 않고, lock 패키지의 전략(ApplyStrategy)이 이 서비스를 감싸서 호출함.
 */
@Service
@RequiredArgsConstructor
public class ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;

    @Transactional
    public Long apply(Long eventId, Long userId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        event.validateOpen(LocalDateTime.now());

        if (applicationRepository.existsByUserIdAndEventId(userId, eventId)) {
            throw new BusinessException(ErrorCode.ALREADY_APPLIED);
        }

        // 1) 남은 자리 확인 후 +1  ← 여러 요청이 같은 값을 읽으면 여기서 문제가 생김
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
