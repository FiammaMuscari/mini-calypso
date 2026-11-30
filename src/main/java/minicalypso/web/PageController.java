package minicalypso.web;

import minicalypso.audit.AuditService;
import minicalypso.persistence.ReportService;
import minicalypso.trading.TradingService;
import minicalypso.trading.Views.Dashboard;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Pantallas del sistema, renderizadas en el servidor con Thymeleaf. */
@Controller
public class PageController {
    private final TradingService trading;
    private final ReportService reports;
    private final AuditService audit;

    public PageController(TradingService trading, ReportService reports, AuditService audit) {
        this.trading = trading;
        this.reports = reports;
        this.audit = audit;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/sin-permiso")
    public String forbidden() {
        return "sin-permiso";
    }

    @GetMapping("/")
    public String home(Model model) {
        return page(model, "inicio");
    }

    @GetMapping("/operaciones")
    public String trades(Model model) {
        return page(model, "operaciones");
    }

    @GetMapping("/clientes")
    public String clients(Model model) {
        return page(model, "clientes");
    }

    @GetMapping("/backoffice")
    public String backOffice(Model model) {
        return page(model, "backoffice");
    }

    @GetMapping("/contabilidad")
    public String accounting(Model model) {
        Dashboard d = trading.dashboard();
        model.addAttribute("balance", reports.run("balance", d.valDate()).orElseThrow());
        return page(model, d, "contabilidad");
    }

    @GetMapping("/reportes")
    public String reportsPage(@RequestParam(name = "id", defaultValue = "exposicion") String id, Model model) {
        Dashboard d = trading.dashboard();
        model.addAttribute("definitions", reports.definitions());
        model.addAttribute("report", reports.run(id, d.valDate())
                .orElseGet(() -> reports.run("exposicion", d.valDate()).orElseThrow()));
        return page(model, d, "reportes");
    }

    @GetMapping("/auditoria")
    @PreAuthorize("hasAnyRole('SUPERVISOR','ADMIN')")
    public String auditPage(Model model) {
        model.addAttribute("events", audit.latest());
        return page(model, "auditoria");
    }

    private String page(Model model, String view) {
        return page(model, trading.dashboard(), view);
    }

    private String page(Model model, Dashboard d, String view) {
        model.addAttribute("d", d);
        model.addAttribute("active", view);
        return view;
    }
}
