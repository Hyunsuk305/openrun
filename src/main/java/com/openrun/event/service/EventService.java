package com.openrun.event.service;

import com.openrun.event.domain.Event;
import com.openrun.event.dto.EventCreateRequest;
import com.openrun.event.dto.EventResponse;
import com.openrun.event.repository.EventRepository;
import com.openrun.global.exception.BusinessException;
import com.openrun.global.exception.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventService {

    private final EventRepository eventRepository;

    @Transactional
    public EventResponse create(EventCreateRequest request) {
        Event event = new Event(request.title(), request.capacity(), request.openAt(), request.closeAt());
        return EventResponse.from(eventRepository.save(event));
    }

    public EventResponse get(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new BusinessException(ErrorCode.EVENT_NOT_FOUND));
        return EventResponse.from(event);
    }

    public List<EventResponse> getAll() {
        return eventRepository.findAll().stream().map(EventResponse::from).toList();
    }
}
