package webattendance.justification.infrastructure;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import webattendance.justification.domain.Incident;
import webattendance.justification.domain.Justification;
import webattendance.justification.domain.Justification.Status;
import webattendance.justification.domain.JustificationRepository;

@Repository
class PostgresJustifications implements JustificationRepository {
    private final JdbcClient jdbc;

    PostgresJustifications(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Justification> find(UUID id) {
        return find(id, "");
    }

    @Override
    public Optional<Justification> lock(UUID id) {
        return find(id, " for update");
    }

    private Optional<Justification> find(UUID id, String lockClause) {
        return jdbc.sql("select * from attendance_justifications where id = :id" + lockClause)
                .param("id", id).query(PostgresJustifications::map).optional();
    }

    @Override
    public List<Justification> list(Status status, LocalDate from, LocalDate to, UUID workerId) {
        String sql = "select * from attendance_justifications where true"
                + (status == null ? "" : " and status = :status")
                + (from == null ? "" : " and incident_date >= :from")
                + (to == null ? "" : " and incident_date <= :to")
                + (workerId == null ? "" : " and worker_id = :workerId")
                + " order by incident_date desc, submitted_at desc, id";
        var query = jdbc.sql(sql);
        if (status != null) query.param("status", status.name());
        if (from != null) query.param("from", from);
        if (to != null) query.param("to", to);
        if (workerId != null) query.param("workerId", workerId);
        return query.query(PostgresJustifications::map).list();
    }

    @Override
    public Set<Incident> approvedBetween(LocalDate from, LocalDate to, UUID workerId) {
        var query = jdbc.sql("""
                select worker_id, incident_date, kind from attendance_justifications
                where status = 'APPROVED' and incident_date between :from and :to
                """ + (workerId == null ? "" : " and worker_id = :workerId"))
                .param("from", from).param("to", to);
        if (workerId != null) query.param("workerId", workerId);
        return query.query((rs, n) -> incident(rs)).set();
    }

    @Override
    public byte[] document(UUID id) {
        return jdbc.sql("select content from justification_documents where justification_id = :id")
                .param("id", id).query((rs, n) -> rs.getBytes(1)).single();
    }

    @Override
    public void insert(Justification request, byte[] bytes) {
        var incident = request.incident();
        jdbc.sql("""
                insert into attendance_justifications
                    (id, worker_id, incident_date, kind, reason, file_name, content_type, document_bytes,
                     due_date, status, submitted_by, submitted_at)
                values (:id, :worker, :date, :kind, :reason, :file, :type, :bytes, :due, :status, :actor, :at)
                """).param("id", request.id()).param("worker", incident.workerId()).param("date", incident.date())
                .param("kind", incident.kind().name()).param("reason", request.reason()).param("file", request.fileName())
                .param("type", request.contentType()).param("bytes", request.documentBytes()).param("due", request.dueDate())
                .param("status", request.status().name()).param("actor", request.submittedBy())
                .param("at", Timestamp.from(request.submittedAt())).update();
        jdbc.sql("insert into justification_documents (justification_id, content) values (:id, :content)")
                .param("id", request.id()).param("content", bytes).update();
    }

    @Override
    public void admit(UUID id, UUID actor, Instant at) {
        jdbc.sql("""
                update attendance_justifications set status = 'PENDING', admitted_by = :actor, admitted_at = :at
                where id = :id
                """).param("actor", actor).param("at", Timestamp.from(at)).param("id", id).update();
    }

    @Override
    public void decide(UUID id, Status status, UUID actor, Instant at, String comment) {
        jdbc.sql("""
                update attendance_justifications set status = :status, decided_by = :actor, decided_at = :at,
                    decision_comment = :comment where id = :id
                """).param("status", status.name()).param("actor", actor).param("at", Timestamp.from(at))
                .param("comment", comment).param("id", id).update();
    }

    private static Justification map(ResultSet rs, int rowNum) throws SQLException {
        return new Justification(rs.getObject("id", UUID.class), incident(rs), rs.getString("reason"),
                rs.getString("file_name"), rs.getString("content_type"), rs.getInt("document_bytes"),
                rs.getObject("due_date", LocalDate.class), Status.valueOf(rs.getString("status")),
                rs.getObject("submitted_by", UUID.class), instant(rs, "submitted_at"),
                rs.getObject("admitted_by", UUID.class), instant(rs, "admitted_at"),
                rs.getObject("decided_by", UUID.class), instant(rs, "decided_at"), rs.getString("decision_comment"));
    }

    private static Incident incident(ResultSet rs) throws SQLException {
        return new Incident(rs.getObject("worker_id", UUID.class), rs.getObject("incident_date", LocalDate.class),
                Incident.Kind.valueOf(rs.getString("kind")));
    }

    private static Instant instant(ResultSet rs, String field) throws SQLException {
        var timestamp = rs.getTimestamp(field);
        return timestamp == null ? null : timestamp.toInstant();
    }
}
