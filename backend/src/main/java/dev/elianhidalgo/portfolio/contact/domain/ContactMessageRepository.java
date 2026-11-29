package dev.elianhidalgo.portfolio.contact.domain;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContactMessageRepository extends JpaRepository<ContactMessage, Long> {

    /** Messages stored in the last 24 hours, measured by the database clock. */
    @Query(value = "select count(*) from contact.message where created_at > now() - interval '24 hours'", nativeQuery = true)
    long countLast24Hours();

    /**
     * Makes every lock wait in the current transaction give up after 5 seconds (SQLSTATE
     * 55P03) instead of waiting indefinitely; reset on commit or rollback.
     */
    @Modifying
    @Query(value = "set local lock_timeout = '5s'", nativeQuery = true)
    void setLockTimeout();

    /**
     * Takes a transaction-scoped advisory lock under {@code key}, waiting while another
     * transaction holds it; released on commit or rollback.
     */
    @Query(value = "select 1 from (select pg_advisory_xact_lock(:key)) as l", nativeQuery = true)
    Integer lockDailyCap(@Param("key") long key);

    /** The inbox, newest first: ids grow with every stored message. */
    List<ContactMessage> findAllByOrderByIdDesc(Pageable pageable);

    /** The inbox after a cursor: messages older than {@code id}, newest first. */
    List<ContactMessage> findByIdLessThanOrderByIdDesc(long id, Pageable pageable);

    long countByReadFalse();
}
