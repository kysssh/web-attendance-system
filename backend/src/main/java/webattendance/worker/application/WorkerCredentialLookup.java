package webattendance.worker.application;

import java.util.Optional;
import java.util.UUID;

/** Consulta de autenticación separada de las consultas de trabajadores. */
public interface WorkerCredentialLookup {
    Optional<String> findPasswordHash(UUID workerId);
}
