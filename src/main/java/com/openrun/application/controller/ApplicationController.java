package com.openrun.application.controller;

import com.openrun.application.dto.ApplyResponse;
import com.openrun.application.lock.ApplyStrategy;
import com.openrun.application.service.ApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * ⚠️ 로그인을 붙이기 전까지는 X-User-Id 헤더로 사용자를 구분합니다.
 *    JWT를 붙이면 @AuthenticationPrincipal 등으로 바꾸세요.
 */
@RestController
@RequestMapping("/api/events/{eventId}/applications")
@RequiredArgsConstructor
public class ApplicationController {

    private final ApplyStrategy applyStrategy;
    private final ApplicationService applicationService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplyResponse apply(@PathVariable Long eventId,
                               @RequestHeader("X-User-Id") Long userId) {
        Long applicationId = applyStrategy.apply(eventId, userId);
        return new ApplyResponse(applicationId, eventId);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@PathVariable Long eventId,
                       @RequestHeader("X-User-Id") Long userId) {
        applicationService.cancel(eventId, userId);
    }
}
