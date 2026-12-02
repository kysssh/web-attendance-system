package webattendance.user.infrastructure;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import webattendance.user.domain.UserRole;

interface UserJpaRepository extends JpaRepository<UserRow, UUID> {
    Optional<UserRow> findByUsername(String username);

    List<UserRow> findAllByOrderByUsernameAsc();

    long countByRole(UserRole role);

    long countByRoleAndActiveTrue(UserRole role);

    @Modifying(clearAutomatically = true)
    @Query("update UserRow u set u.passwordHash = :hash where u.id = :id")
    void updatePassword(UUID id, String hash);

    @Modifying(clearAutomatically = true)
    @Query("""
            update UserRow u set u.passwordHash = :newHash
            where u.id = :id and u.active = true and u.passwordHash = :currentHash
            """)
    int updatePasswordIfCurrent(UUID id, String currentHash, String newHash);

    @Modifying(clearAutomatically = true)
    @Query("update UserRow u set u.active = :active where u.id = :id")
    void updateStatus(UUID id, boolean active);

    @Modifying(clearAutomatically = true)
    @Query("update UserRow u set u.workerId = :workerId where u.id = :id")
    void updateWorker(UUID id, UUID workerId);
}
