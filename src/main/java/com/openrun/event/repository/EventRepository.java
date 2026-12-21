package com.openrun.event.repository;

import com.openrun.event.domain.Event;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {

    /**
     * 비관적 락(3편).
     * 조회할 때 row에 쓰기 락을 걸어서, 같은 이벤트를 조회하려는 다른 트랜잭션은
     * 이 트랜잭션이 커밋(또는 롤백)될 때까지 기다리게 됨.
     * 실제 SQL: select ... from events where id=? for update  (계열)
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.id = :id")
    Optional<Event> findByIdForUpdate(@Param("id") Long id);
}
