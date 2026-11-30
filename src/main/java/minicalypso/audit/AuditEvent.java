package minicalypso.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Una linea de auditoria: quien hizo que, cuando y con que resultado. */
@Entity
@Table(name = "audit_event")
public class AuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_time", nullable = false)
    private Instant eventTime;

    @Column(nullable = false, length = 40)
    private String username;

    @Column(name = "action_name", nullable = false, length = 60)
    private String actionName;

    @Column(length = 500)
    private String detail;

    @Column(nullable = false, length = 20)
    private String outcome;

    protected AuditEvent() {}

    public AuditEvent(Instant eventTime, String username, String actionName, String detail, String outcome) {
        this.eventTime = eventTime;
        this.username = username;
        this.actionName = actionName;
        this.detail = detail;
        this.outcome = outcome;
    }

    public Long getId() { return id; }
    public Instant getEventTime() { return eventTime; }

    /** Fecha y hora en UTC, para mostrar. */
    public String getEventTimeText() {
        return java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
                .withZone(java.time.ZoneOffset.UTC).format(eventTime);
    }
    public String getUsername() { return username; }
    public String getActionName() { return actionName; }
    public String getDetail() { return detail; }
    public String getOutcome() { return outcome; }
}
