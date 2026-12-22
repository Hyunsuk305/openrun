package com.openrun.application.lock;

/**
 * 선착순 신청 방식(락 전략).
 * application.yml 의 openrun.lock 값에 따라 구현체 하나만 빈으로 등록됨.
 *
 * | openrun.lock | 구현체                     | 편   |
 * |--------------|----------------------------|------|
 * | none         | NoLockStrategy             | 2편  |
 * | pessimistic  | PessimisticLockStrategy    | 3편  |
 * | optimistic   | OptimisticLockStrategy     | 4편  |
 * | atomic       | AtomicUpdateStrategy       | 5편  |
 * | redis        | RedisLockStrategy          | 6편  |
 * | redis-wrong  | RedisLockWrongOrderStrategy| 6편 (일부러 틀린 순서) |
 */
public interface ApplyStrategy {

    /** @return 생성된 신청(Application) id */
    Long apply(Long eventId, Long userId);
}
