package webattendance.user.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {
    Optional<UserCredentials> findCredentials(String username);

    Optional<UserCredentials> findCredentials(UUID id);

    Optional<UserAccount> find(UUID id);

    List<UserAccount> list();

    void insert(UserAccount account, String passwordHash);

    void updatePassword(UUID id, String passwordHash);

    boolean updatePasswordIfCurrent(UUID id, String currentHash, String newHash);

    void updateStatus(UUID id, boolean active);

    void updateWorker(UUID id, UUID workerId);

    /** Serializa los cambios en las cuentas administrativas hasta el fin de la transacción. */
    void lockAdministratorChanges();

    long countByRole(UserRole role);

    long countActiveByRole(UserRole role);
}
