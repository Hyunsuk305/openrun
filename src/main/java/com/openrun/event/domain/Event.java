package com.openrun.event.domain;

import com.openrun.global.exception.BusinessException;
import com.openrun.global.exception.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "events")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private int appliedCount;

    @Column(nullable = false)
    private LocalDateTime openAt;

    private LocalDateTime closeAt;

    // ⚠️ @Version 필드는 4편(낙관적 락)에서 추가하세요.
    //    지금 넣으면 '락 없음' 상태에서도 충돌이 감지돼서 정원 초과가 재현되지 않습니다.

    public Event(String title, int capacity, LocalDateTime openAt, LocalDateTime closeAt) {
        this.title = title;
        this.capacity = capacity;
        this.appliedCount = 0;
        this.openAt = openAt;
        this.closeAt = closeAt;
    }

    public void validateOpen(LocalDateTime now) {
        if (now.isBefore(openAt)) {
            throw new BusinessException(ErrorCode.NOT_OPENED);
        }
        if (closeAt != null && now.isAfter(closeAt)) {
            throw new BusinessException(ErrorCode.CLOSED);
        }
    }

    /** 정원 확인 후 신청 인원 +1. 동시성 문제가 생기는 바로 그 지점. */
    public void increase() {
        if (appliedCount >= capacity) {
            throw new BusinessException(ErrorCode.SOLD_OUT);
        }
        appliedCount++;
    }

    public void decrease() {
        if (appliedCount > 0) {
            appliedCount--;
        }
    }

    public int getRemaining() {
        return Math.max(capacity - appliedCount, 0);
    }
}
