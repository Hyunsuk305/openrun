package com.openrun.event.repository;

import com.openrun.event.domain.Event;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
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

    /**
     * 조건부 UPDATE (5편).
     * "남은 자리 확인"과 "+1"을 UPDATE 한 번으로 처리함.
     *  - 반환값 1: 자리가 있어서 +1 성공
     *  - 반환값 0: 이미 정원이 차서 WHERE 조건에 안 맞음 → 마감
     *
     * PostgreSQL은 같은 row를 UPDATE하려는 요청이 동시에 오면 뒤 요청을 잠깐 기다리게 하고,
     * 앞 요청이 커밋되면 바뀐 값으로 WHERE 조건을 다시 확인함. 그래서 정원을 넘지 않음.
     *
     * 벌크 UPDATE는 @Version을 자동으로 올리지 않아서 version도 직접 +1 해 줌
     * (다른 방식과 섞여 실행될 때 버전이 어긋나지 않도록).
     */
    @Modifying
    @Query("""
            update Event e
               set e.appliedCount = e.appliedCount + 1,
                   e.version = e.version + 1
             where e.id = :id
               and e.appliedCount < e.capacity
            """)
    int increaseIfAvailable(@Param("id") Long id);
}
