package minicalypso.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import minicalypso.persistence.ReportService;
import minicalypso.trading.TradingService;
import minicalypso.trading.Views.ActionResult;
import minicalypso.trading.Views.TradeRow;
import minicalypso.trading.Views.TransferRow;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * API REST del book. Usa la misma logica, permisos y auditoria que la web.
 * Autenticacion: sesion o HTTP Basic. Los POST piden token CSRF (GET /api/v1/csrf).
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Book Pymes", description = "Operaciones, workflow, cierre diario y reportes")
public class TradeApiController {
    private final TradingService trading;
    private final ReportService reports;

    public TradeApiController(TradingService trading, ReportService reports) {
        this.trading = trading;
        this.reports = reports;
    }

    @GetMapping("/trades")
    @Operation(summary = "Lista de operaciones")
    public List<TradeRow> trades() {
        return trading.trades();
    }

    @GetMapping("/trades/{id}")
    @Operation(summary = "Una operacion")
    public TradeRow trade(@PathVariable long id) {
        return trading.trade(id);
    }

    @GetMapping("/trades/{id}/transfers")
    @Operation(summary = "Pagos y cobros de una operacion")
    public List<TransferRow> transfers(@PathVariable long id) {
        return trading.transfers(id);
    }

    @PostMapping("/trades/{id}/actions/{action}")
    @Operation(summary = "Accion de workflow: VERIFY, CONFIRM o CANCEL")
    public ActionResult action(@PathVariable long id, @PathVariable String action) {
        return trading.tradeAction(id, action);
    }

    @PostMapping("/trades/{id}/approval")
    @Operation(summary = "Aprobacion de supervisor (cuatro ojos)")
    public ActionResult approve(@PathVariable long id) {
        return trading.approve(id);
    }

    @PostMapping("/scenarios/{id}")
    @Operation(summary = "Carga las operaciones de un caso pyme")
    public ActionResult scenario(@PathVariable String id) {
        return trading.runScenario(id);
    }

    @PostMapping("/end-of-day")
    @Operation(summary = "Corre el cierre diario (1 a 90 dias)")
    public ActionResult endOfDay(@RequestParam Integer days) {
        return trading.endOfDay(days);
    }

    @GetMapping("/reports")
    @Operation(summary = "Reportes SQL disponibles")
    public List<Map<String, String>> reportList() {
        return reports.definitions().stream()
                .map(d -> Map.of("id", d.id(), "title", d.title(), "purpose", d.purpose()))
                .collect(Collectors.toList());
    }

    @GetMapping("/reports/{id}")
    @Operation(summary = "Corre un reporte SQL")
    public ResponseEntity<Map<String, Object>> report(@PathVariable String id) {
        return reports.run(id, trading.valDate())
                .map(r -> ResponseEntity.ok(Map.<String, Object>of(
                        "id", r.definition().id(), "title", r.definition().title(),
                        "columns", r.columns(), "rows", r.rows())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/csrf")
    @Operation(summary = "Token CSRF para los POST de la API")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }
}
