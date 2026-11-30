package minicalypso;

import com.jayway.jsonpath.JsonPath;
import minicalypso.audit.AuditRepository;
import minicalypso.security.AppUserRepository;
import minicalypso.trading.TradingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Prueba el monolito completo: login, permisos, CSRF, headers, API,
 * validaciones, cuatro ojos, reportes SQL, auditoria y pantallas.
 */
@SpringBootTest(properties = {
        "MC_PASS_OPERADOR=clave-operador-test",
        "MC_PASS_BACKOFFICE=clave-backoffice-test",
        "MC_PASS_SUPERVISORA=clave-supervisora-test",
        "MC_PASS_ADMIN=clave-admin-test",
        "minicalypso.demo-data=false"})
@AutoConfigureMockMvc
class MonolithIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired TradingService trading;
    @Autowired AuditRepository auditRepo;
    @Autowired AppUserRepository userRepo;

    static final RequestPostProcessor OPERADOR = user("operador").roles("OPERADOR");
    static final RequestPostProcessor BACKOFFICE = user("backoffice").roles("BACKOFFICE");
    static final RequestPostProcessor SUPERVISORA = user("supervisora").roles("SUPERVISOR");
    static final RequestPostProcessor ADMIN = user("admin").roles("ADMIN");

    @BeforeEach
    void freshBook() {
        trading.initialize(false);
    }

    // ---------- login ----------

    @Test
    void loginPageIsPublicAndEverythingElseNeedsLogin() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/api/v1/trades").accept(MediaType.APPLICATION_JSON)).andExpect(status().isUnauthorized());
    }

    @Test
    void loginWithTheRightPassword() throws Exception {
        mvc.perform(formLogin("/login").user("operador").password("clave-operador-test"))
                .andExpect(authenticated().withUsername("operador").withRoles("OPERADOR"));
        mvc.perform(formLogin("/login").user("operador").password("otra-clave-mala"))
                .andExpect(unauthenticated()).andExpect(redirectedUrl("/login?error"));
        mvc.perform(formLogin("/login").user("nadie").password("clave-operador-test"))
                .andExpect(unauthenticated());
    }

    @Test
    void fiveFailuresLockTheUser() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(formLogin("/login").user("admin").password("clave-equivocada-" + i)).andExpect(unauthenticated());
        }
        mvc.perform(formLogin("/login").user("admin").password("clave-admin-test")).andExpect(unauthenticated());
        assertThat(auditRepo.countByUsernameAndActionName("admin", "LOGIN")).isGreaterThanOrEqualTo(6);
    }

    @Test
    void passwordsAreStoredHashed() {
        String hash = userRepo.findByUsername("operador").orElseThrow().getPasswordHash();
        assertThat(hash).startsWith("$2a$12$").doesNotContain("clave-operador-test");
    }

    @Test
    void securityHeaders() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    // ---------- permisos y CSRF ----------

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/acciones/reiniciar").with(ADMIN)).andExpect(status().isForbidden());
    }

    @Test
    void eachRoleOnlyDoesItsJob() throws Exception {
        mvc.perform(post("/acciones/reiniciar").with(OPERADOR).with(csrf()))
                .andExpect(status().isForbidden()).andExpect(forwardedUrl("/sin-permiso"));
        mvc.perform(post("/acciones/cierre").param("dias", "1").with(OPERADOR).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/auditoria").with(OPERADOR)).andExpect(status().isForbidden());
        mvc.perform(post("/acciones/cierre").param("dias", "1").with(BACKOFFICE).with(csrf()))
                .andExpect(status().is3xxRedirection()).andExpect(redirectedUrl("/backoffice"));
    }

    @Test
    void redirectsOnlyToOwnPages() throws Exception {
        mvc.perform(post("/acciones/escenario").param("id", "importador-spot").param("volver", "https://evil.example")
                        .with(OPERADOR).with(csrf()))
                .andExpect(redirectedUrl("/"));
    }

    // ---------- API, cuatro ojos y auditoria ----------

    @Test
    void fourEyesThroughTheApi() throws Exception {
        mvc.perform(post("/api/v1/scenarios/exportador-forward").with(OPERADOR).with(csrf()))
                .andExpect(status().isOk());
        String body = mvc.perform(get("/api/v1/trades").with(OPERADOR)).andReturn().getResponse().getContentAsString();
        List<Object> ids = JsonPath.read(body, "$[?(@.counterparty == 'EXPORTADORA_PATAGONIA')].id");
        long id = ((Number) ids.get(0)).longValue();
        mvc.perform(get("/api/v1/trades/" + id).with(OPERADOR))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.enteredBy").value("operador"))
                .andExpect(jsonPath("$.needsApproval").value(true));

        mvc.perform(post("/api/v1/trades/" + id + "/approval").with(OPERADOR).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/trades/" + id + "/approval").with(SUPERVISORA).with(csrf()))
                .andExpect(jsonPath("$.ok").value(true));
        mvc.perform(post("/api/v1/trades/" + id + "/actions/VERIFY").with(OPERADOR).with(csrf()))
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message").value(startsWith("No se puede verificar")));
        mvc.perform(post("/api/v1/trades/" + id + "/actions/VERIFY").with(BACKOFFICE).with(csrf()))
                .andExpect(jsonPath("$.ok").value(true));
        mvc.perform(get("/api/v1/trades/" + id).with(BACKOFFICE))
                .andExpect(jsonPath("$.status").value("VERIFIED"))
                .andExpect(jsonPath("$.approver").value("supervisora"));

        assertThat(auditRepo.countByUsernameAndActionName("supervisora", "APROBAR")).isPositive();
        assertThat(auditRepo.countByUsernameAndActionName("backoffice", "TRADE_VERIFY")).isPositive();
    }

    @Test
    void apiAcceptsHttpBasic() throws Exception {
        mvc.perform(get("/api/v1/trades").with(httpBasic("backoffice", "clave-backoffice-test")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/trades").with(httpBasic("backoffice", "clave-mala-123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidInputIsRejected() throws Exception {
        mvc.perform(post("/api/v1/end-of-day").param("days", "999").with(BACKOFFICE).with(csrf()))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/trades/abc/actions/VERIFY").with(BACKOFFICE).with(csrf()))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/trades/1/actions/MATURE").with(BACKOFFICE).with(csrf()))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/scenarios/no-existe").with(OPERADOR).with(csrf()))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/trades/999999").with(BACKOFFICE)).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/reports/drop-table").with(BACKOFFICE)).andExpect(status().isNotFound());
    }

    @Test
    void sqlReportsReadTheDatabase() throws Exception {
        mvc.perform(post("/api/v1/scenarios/importador-forward").with(OPERADOR).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/v1/scenarios/importador-spot").with(OPERADOR).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/v1/reports/exposicion").with(BACKOFFICE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0][0]").value("IMPORTADORA_DEL_SUR"));
        mvc.perform(post("/api/v1/end-of-day").param("days", "5").with(BACKOFFICE).with(csrf())).andExpect(status().isOk());
        String body = mvc.perform(get("/api/v1/reports/balance").with(BACKOFFICE)).andReturn().getResponse().getContentAsString();
        List<Object> rows = JsonPath.read(body, "$.rows");
        assertThat(rows).isNotEmpty();
    }

    // ---------- pantallas ----------

    @Test
    void everyScreenRenders() throws Exception {
        mvc.perform(post("/acciones/escenario").param("id", "prestamo").with(OPERADOR).with(csrf()));
        mvc.perform(post("/acciones/cierre").param("dias", "31").with(BACKOFFICE).with(csrf()));
        for (String page : new String[]{"/", "/operaciones", "/clientes", "/backoffice", "/contabilidad",
                "/reportes", "/reportes?id=balance", "/reportes?id=vencidos", "/auditoria"}) {
            mvc.perform(get(page).with(ADMIN)).andExpect(status().isOk());
        }
        mvc.perform(get("/operaciones").with(SUPERVISORA)).andExpect(status().isOk());
    }
}
