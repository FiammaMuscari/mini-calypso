package minicalypso.security;

import minicalypso.audit.AuditService;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationFailureLockedEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Escucha los eventos de login de Spring Security: cuenta los intentos
 * fallidos (5 bloquean el usuario 5 minutos) y deja todo en la auditoria.
 */
@Component
public class LoginAttemptListener {
    private final AppUserRepository users;
    private final AuditService audit;

    public LoginAttemptListener(AppUserRepository users, AuditService audit) {
        this.users = users;
        this.audit = audit;
    }

    @EventListener
    @Transactional
    public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
        String name = String.valueOf(event.getAuthentication().getName());
        users.findByUsername(name).ifPresent(u -> {
            u.registerFailure(Instant.now());
            users.save(u);
        });
        audit.record(name, "LOGIN", "Clave o usuario incorrectos", AuditService.DENIED);
    }

    @EventListener
    public void onLocked(AuthenticationFailureLockedEvent event) {
        audit.record(String.valueOf(event.getAuthentication().getName()), "LOGIN", "Usuario bloqueado", AuditService.DENIED);
    }

    @EventListener
    @Transactional
    public void onSuccess(AuthenticationSuccessEvent event) {
        String name = event.getAuthentication().getName();
        users.findByUsername(name).ifPresent(u -> {
            if (u.getFailedAttempts() > 0 || u.getLockedUntil() != null) {
                u.registerSuccess();
                users.save(u);
            }
        });
        audit.record(name, "LOGIN", "Ingreso correcto", AuditService.OK);
    }
}
