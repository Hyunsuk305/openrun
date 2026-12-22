package com.openrun.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값이 올바르지 않습니다."),
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "사용자를 찾을 수 없습니다."),
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "이벤트를 찾을 수 없습니다."),
    APPLICATION_NOT_FOUND(HttpStatus.NOT_FOUND, "신청 내역이 없습니다."),
    NOT_OPENED(HttpStatus.BAD_REQUEST, "아직 신청 시간이 아닙니다."),
    CLOSED(HttpStatus.BAD_REQUEST, "신청 기간이 끝났습니다."),
    ALREADY_APPLIED(HttpStatus.CONFLICT, "이미 신청한 이벤트입니다."),
    SOLD_OUT(HttpStatus.GONE, "정원이 마감되었습니다."),
    RETRY_EXHAUSTED(HttpStatus.SERVICE_UNAVAILABLE, "요청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    LOCK_ACQUIRE_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "요청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;
}
