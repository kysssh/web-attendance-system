package webattendance.worker.application;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import webattendance.worker.domain.Worker;
import webattendance.worker.domain.WorkerType;

/** Coordina el registro y la búsqueda de trabajadores. */
@Service
public class WorkerService {
    private final WorkerRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom random = new SecureRandom();

    public WorkerService(WorkerRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    public Registration register(String name, WorkerType type) {
        var worker = new Worker(UUID.randomUUID(), name.strip(), type);
        var passwordBytes = new byte[24];
        random.nextBytes(passwordBytes);
        String initialPassword = Base64.getUrlEncoder().withoutPadding().encodeToString(passwordBytes);
        repository.create(worker, passwordEncoder.encode(initialPassword));
        return new Registration(worker, initialPassword);
    }

    public Worker find(UUID id) {
        return repository.find(id).orElseThrow(WorkerNotFoundException::new);
    }

    public List<Worker> list() {
        return repository.list();
    }

    public record Registration(Worker worker, String initialPassword) {
        @Override
        public String toString() {
            return "Registration[worker=" + worker + "]";
        }
    }
}
