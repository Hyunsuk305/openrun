package com.openrun.application.repository;

import com.openrun.application.domain.Application;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApplicationRepository extends JpaRepository<Application, Long> {

    boolean existsByUserIdAndEventId(Long userId, Long eventId);

    Optional<Application> findByUserIdAndEventId(Long userId, Long eventId);

    long countByEventId(Long eventId);
}
