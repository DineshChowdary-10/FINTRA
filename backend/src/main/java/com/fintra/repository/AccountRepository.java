package com.fintra.repository;

import com.fintra.entity.Account;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountRepository extends JpaRepository<Account, Long> {

    List<Account> findByUserIdAndArchivedFalseOrderByNameAsc(Long userId);

    List<Account> findByUserIdOrderByArchivedAscNameAsc(Long userId);

    Optional<Account> findByIdAndUserId(Long id, Long userId);

  @Query(value = "SELECT * FROM accounts WHERE id = :id AND user_id = :userId FOR UPDATE", nativeQuery = true)
Optional<Account> findByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);
    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);
}
