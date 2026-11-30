package minicalypso.web;

import minicalypso.trading.InvalidInputException;
import minicalypso.trading.TradingService;
import minicalypso.trading.Views.ActionResult;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Botones de la interfaz. Cada uno es un POST con token CSRF; el permiso lo
 * controla TradingService. Despues de actuar redirige (patron Post/Redirect/Get)
 * solo a pantallas propias: nunca a una URL que venga en el pedido.
 */
@Controller
@RequestMapping("/acciones")
public class ActionController {
    static final Set<String> PAGES = Set.of("/", "/operaciones", "/clientes", "/backoffice", "/contabilidad");

    private final TradingService trading;

    public ActionController(TradingService trading) {
        this.trading = trading;
    }

    @PostMapping("/escenario")
    public String scenario(@RequestParam String id, @RequestParam(defaultValue = "/") String volver, RedirectAttributes ra) {
        return done(ra, volver, () -> trading.runScenario(id));
    }

    @PostMapping("/trade/{id}/{accion}")
    public String tradeAction(@PathVariable long id, @PathVariable String accion,
                              @RequestParam(defaultValue = "/operaciones") String volver, RedirectAttributes ra) {
        return done(ra, volver, () -> trading.tradeAction(id, accion));
    }

    @PostMapping("/aprobar/{id}")
    public String approve(@PathVariable long id, @RequestParam(defaultValue = "/operaciones") String volver,
                          RedirectAttributes ra) {
        return done(ra, volver, () -> trading.approve(id));
    }

    @PostMapping("/sdi")
    public String sdi(@RequestParam String cliente, @RequestParam String moneda,
                      @RequestParam(defaultValue = "/operaciones") String volver, RedirectAttributes ra) {
        return done(ra, volver, () -> trading.addSdi(cliente, moneda));
    }

    @PostMapping("/tarea")
    public String task(@RequestParam String nombre, RedirectAttributes ra) {
        return done(ra, "/backoffice", () -> trading.runTask(nombre));
    }

    @PostMapping("/cierre")
    public String endOfDay(@RequestParam Integer dias, RedirectAttributes ra) {
        return done(ra, "/backoffice", () -> trading.endOfDay(dias));
    }

    @PostMapping("/verificar-pendientes")
    public String verifyPending(RedirectAttributes ra) {
        return done(ra, "/operaciones", trading::verifyPending);
    }

    @PostMapping("/confirmar")
    public String confirmAll(RedirectAttributes ra) {
        return done(ra, "/operaciones", trading::confirmAll);
    }

    @PostMapping("/estres")
    public String shock(@RequestParam Integer pct, RedirectAttributes ra) {
        return done(ra, "/backoffice", () -> trading.shock(pct));
    }

    @PostMapping("/demo")
    public String demo(RedirectAttributes ra) {
        return done(ra, "/", trading::runFullDemo);
    }

    @PostMapping("/reiniciar")
    public String reset(RedirectAttributes ra) {
        return done(ra, "/", trading::reset);
    }

    private String done(RedirectAttributes ra, String volver, Supplier<ActionResult> op) {
        try {
            ActionResult r = op.get();
            ra.addFlashAttribute("flash", r.message());
            ra.addFlashAttribute("flashOk", r.ok());
        } catch (InvalidInputException e) {
            ra.addFlashAttribute("flash", "Dato invalido: " + e.getMessage());
            ra.addFlashAttribute("flashOk", false);
        } catch (NoSuchElementException e) {
            ra.addFlashAttribute("flash", "No existe esa operacion.");
            ra.addFlashAttribute("flashOk", false);
        }
        return "redirect:" + (PAGES.contains(volver) ? volver : "/");
    }
}
