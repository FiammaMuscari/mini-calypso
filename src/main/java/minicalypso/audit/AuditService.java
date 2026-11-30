package minicalypso.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Registro de auditoria en la base. Se escribe en su propia transaccion:
 * aunque la operacion falle, el intento queda registrado.
 */
@Service
public class AuditService {
    public static final String OK = "OK";
    public static final String REJECTED = "RECHAZADO";
    public static final String DENIED = "DENEGADO";

    private final AuditRepository repo;
    private final Clock clock = Clock.systemUTC();

    public AuditService(AuditRepository repo) {
        this.repo = repo;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String username, String action, String detail, String outcome) {
        repo.save(new AuditEvent(Instant.now(clock), clean(username, 40), clean(action, 60), clean(detail, 500), outcome));
    }

    @Transactional(readOnly = true)
    public List<AuditEvent> latest() {
        return repo.findTop200ByOrderByIdDesc();
    }

    /** Valores que vienen del usuario: sin saltos de linea ni caracteres de control, y con largo maximo. */
    static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        String c = s.replaceAll("\\p{Cntrl}", " ");
        return c.length() > max ? c.substring(0, max) : c;
    }
}
