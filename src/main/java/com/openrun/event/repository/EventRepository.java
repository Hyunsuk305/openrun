package com.openrun.event.repository;

import com.openrun.event.domain.Event;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, Long> {

    // 3편(비관적 락)에서 추가 예정
    // @Lock(LockModeType.PESSIMISTIC_WRITE)
    // @Query("select e from Event e where e.id = :id")
    // Optional<Event> findByIdForUpdate(@Param("id") Long id);
}
