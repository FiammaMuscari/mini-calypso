package minicalypso.api;

import jakarta.annotation.PreDestroy;
import minicalypso.api.Dtos.ActionResult;
import minicalypso.api.Dtos.BalanceView;
import minicalypso.api.Dtos.ConfigView;
import minicalypso.api.Dtos.EndOfDayResult;
import minicalypso.api.Dtos.EventView;
import minicalypso.api.Dtos.ExtensionView;
import minicalypso.api.Dtos.NewTradeRequest;
import minicalypso.api.Dtos.PositionView;
import minicalypso.api.Dtos.PostingView;
import minicalypso.api.Dtos.Reference;
import minicalypso.api.Dtos.Status;
import minicalypso.api.Dtos.TaskView;
import minicalypso.api.Dtos.TradeDetail;
import minicalypso.api.Dtos.TradeView;
import minicalypso.api.Dtos.TransferView;
import minicalypso.core.Platform;
import minicalypso.core.bo.Transfer;
import minicalypso.core.domain.Action;
import minicalypso.core.domain.Bond;
import minicalypso.core.domain.Direction;
import minicalypso.core.domain.FXSpot;
import minicalypso.core.domain.Product;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.extension.DomainValues;
import minicalypso.core.workflow.WorkflowResult;
import minicalypso.core.workflow.WorkflowTransition;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Sostiene la plataforma (core + extensiones del banco) para la API.
 *
 * Es una demo publica con datos ficticios: hay una sola plataforma en
 * memoria, todas las operaciones pasan de a una (synchronized) y, si se
 * llega al maximo de trades, el ambiente se reinicia solo.
 */
@Service
public class BookService {
    static final Set<String> FX_PAIRS = Set.of("USD/ARS", "EUR/ARS", "EUR/USD");
    private static final ZoneId BUENOS_AIRES = ZoneId.of("America/Argentina/Buenos_Aires");

    private final int maxTrades;
    private final boolean seed;
    private final String csvFile;
    private Platform platform;
    private LocalDate valDate;

    public BookService(@Value("${minicalypso.max-trades:300}") int maxTrades,
                       @Value("${minicalypso.seed:true}") boolean seed,
                       @Value("${minicalypso.csv-file:#{systemProperties['java.io.tmpdir']}/mini-calypso/trades.csv}") String csvFile) {
        this.maxTrades = maxTrades;
        this.seed = seed;
        this.csvFile = csvFile;
        reset();
    }

    /** Ambiente nuevo: base vacia, fecha de hoy y, si corresponde, operaciones de ejemplo. */
    public final synchronized void reset() {
        if (platform != null) {
            platform.close();
        }
        // el CSV del banco va a una carpeta temporal del servidor, no a la del codigo
        platform = Platform.start(DomainValues.load().with("task.TradeCsvReport.OUTPUT_FILE", csvFile));
        valDate = businessDay(LocalDate.now(BUENOS_AIRES));
        if (seed) {
            seedExamples();
        }
    }

    @PreDestroy
    public synchronized void close() {
        platform.close();
    }

    // ---------- escritura ----------

    public synchronized ActionResult enter(NewTradeRequest r) {
        String notice = null;
        if (platform.services().trades().findAll().size() >= maxTrades) {
            reset();
            notice = "La demo llego al maximo de " + maxTrades + " operaciones y se reinicio.";
        }
        Product product = product(r.productType(), r.productKey());
        Trade t = new Trade(product, r.counterparty(), r.book(), Direction.valueOf(r.direction()),
                r.quantity(), r.price(), valDate, addBusinessDays(valDate, 2));
        return result(platform.enter(t), notice);
    }

    public synchronized ActionResult apply(long id, String action) {
        Action a;
        if ("VERIFY".equals(action)) {
            a = Action.VERIFY;
        } else if ("CANCEL".equals(action)) {
            a = Action.CANCEL;
        } else {
            throw new IllegalArgumentException("Accion no permitida");
        }
        return result(platform.apply(id, a), null);
    }

    public synchronized ActionResult amend(long id, BigDecimal quantity, BigDecimal price) {
        Trade t = platform.find(id);
        return result(platform.amend(id, quantity, price, t.getSettleDate()), null);
    }

    /** Corre el batch del dia (tareas configuradas) y pasa al dia habil siguiente. */
    public synchronized EndOfDayResult endOfDay() {
        LocalDate processed = valDate;
        List<TaskView> tasks = platform.runScheduledTasks(processed).stream().map(TaskView::of).collect(Collectors.toList());
        valDate = addBusinessDays(valDate, 1);
        return new EndOfDayResult(processed, valDate, tasks);
    }

    // ---------- lectura ----------

    public synchronized Status status() {
        List<Trade> trades = platform.services().trades().findAll();
        int pendingTransfers = (int) platform.services().transfers().findAll().stream()
                .filter(x -> x.getStatus() == Transfer.Status.PENDING).count();
        return new Status(valDate, trades.size(),
                (int) trades.stream().filter(t -> t.getStatus() == TradeStatus.PENDING).count(),
                (int) trades.stream().filter(t -> t.getStatus() == TradeStatus.VERIFIED).count(),
                pendingTransfers, platform.services().postings().findAll().size(), platform.services().events().count(),
                platform.engineNames());
    }

    public synchronized List<TradeView> trades() {
        List<TradeView> out = new ArrayList<>();
        for (Trade t : platform.services().trades().findAll()) {
            out.add(view(t));
        }
        return out;
    }

    public synchronized TradeDetail trade(long id) {
        Trade t = platform.find(id);
        return new TradeDetail(view(t),
                platform.services().transfers().findByTrade(id).stream().map(TransferView::of).collect(Collectors.toList()),
                platform.services().postings().findByTrade(id).stream().map(PostingView::of).collect(Collectors.toList()),
                platform.services().events().findByTrade(id));
    }

    public synchronized List<TransferView> transfers() {
        return platform.services().transfers().findAll().stream().map(TransferView::of).collect(Collectors.toList());
    }

    public synchronized List<PostingView> postings() {
        return platform.services().postings().findAll().stream().map(PostingView::of).collect(Collectors.toList());
    }

    public synchronized List<BalanceView> trialBalance() {
        return platform.services().postings().trialBalance().stream().map(BalanceView::of).collect(Collectors.toList());
    }

    public synchronized List<PositionView> positions() {
        return platform.services().trades().positions().stream().map(PositionView::of).collect(Collectors.toList());
    }

    public synchronized List<EventView> events(int limit) {
        return platform.services().events().latest(Math.max(1, Math.min(limit, 200))).stream()
                .map(EventView::of).collect(Collectors.toList());
    }

    public synchronized Reference reference() {
        List<Map<String, String>> cps = new ArrayList<>();
        platform.services().reference().legalEntities().forEach(le -> cps.add(Map.of("code", le.code(), "name", le.name())));
        List<Map<String, String>> books = new ArrayList<>();
        platform.services().reference().books().forEach(b -> books.add(Map.of("name", b.name(), "description", b.description())));
        List<Map<String, Object>> products = new ArrayList<>();
        for (Bond b : platform.services().reference().bonds()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "Bond");
            m.put("key", b.getIsin());
            m.put("label", b.getIssuer() + " " + b.getCouponRate().movePointRight(2).stripTrailingZeros().toPlainString()
                    + "% " + b.getMaturityDate().getYear());
            m.put("currency", b.getCurrency());
            products.add(m);
        }
        for (String pair : FX_PAIRS.stream().sorted().toList()) {
            products.add(Map.of("type", "FXSpot", "key", pair, "label", "Contado " + pair, "currency", pair.substring(4)));
        }
        return new Reference(cps, books, products);
    }

    public synchronized ConfigView config() {
        DomainValues dv = platform.services().domainValues();
        List<ExtensionView> ext = new ArrayList<>();
        for (Map.Entry<String, String> e : platform.extensions().resolutions().entrySet()) {
            String[] key = e.getKey().split(":", 2);
            ext.add(new ExtensionView(key[0], key[1], e.getValue(),
                    e.getValue().startsWith("customx.") ? "banco" : "core"));
        }
        List<Map<String, Object>> wf = new ArrayList<>();
        for (WorkflowTransition t : platform.workflow().transitions()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("from", t.from().name());
            m.put("action", t.action().name());
            m.put("to", t.to().name());
            m.put("rules", t.rules());
            wf.add(m);
        }
        return new ConfigView(ext, wf, dv.list("accounting.rules"), dv.list("scheduled.tasks"),
                dv.withPrefix("rule.CheckLimit.MAX_EXPOSURE."));
    }

    // ---------- internos ----------

    private TradeView view(Trade t) {
        List<String> actions = new ArrayList<>();
        for (WorkflowTransition tr : platform.workflow().transitions()) {
            if (tr.from() == t.getStatus()) {
                actions.add(tr.action().name());
            }
        }
        return TradeView.of(t, actions);
    }

    private ActionResult result(WorkflowResult r, String notice) {
        return new ActionResult(r.accepted(), r.messages(), r.trade().getId() == 0 ? null : view(r.trade()), notice);
    }

    private Product product(String type, String key) {
        if ("Bond".equals(type)) {
            return platform.services().reference().findBond(key)
                    .orElseThrow(() -> new IllegalArgumentException("Bono inexistente"));
        }
        if ("FXSpot".equals(type) && FX_PAIRS.contains(key)) {
            return FXSpot.parse(key);
        }
        throw new IllegalArgumentException("Producto invalido");
    }

    /**
     * Operaciones de ejemplo, para que la demo arranque con historia:
     * dos dias atras se cargan y verifican operaciones que liquidan ayer, se
     * corren los cierres (transferencias liquidadas y asientos de banco) y
     * despues se cargan las del dia en distintos estados.
     */
    private void seedExamples() {
        LocalDate today = valDate;
        Bond tesoro = bond("AR0000000001");
        Bond provincia = bond("AR0000000002");
        Bond energia = bond("AR0000000003");

        // ---- hace dos dias habiles: operaciones que ya se liquidaron ----
        valDate = addBusinessDays(today, -2);
        LocalDate d0 = valDate;
        LocalDate settleOld = addBusinessDays(d0, 1);
        verify(seed(tesoro, "BANCO_CORRESPONSAL", "TESORERIA", Direction.BUY, "100000", "98.50", d0, settleOld));
        verify(seed(FXSpot.parse("USD/ARS"), "IMPORTADORA_DEL_SUR", "PYMES", Direction.BUY, "120000", "1445", d0, settleOld));
        verify(seed(FXSpot.parse("USD/ARS"), "EXPORTADORA_PATAGONIA", "PYMES", Direction.SELL, "80000", "1440", d0, settleOld));
        verify(seed(provincia, "BANCO_CORRESPONSAL", "TESORERIA", Direction.BUY, "50000000", "101.20", d0, settleOld));
        long wrong = seed(FXSpot.parse("EUR/ARS"), "AGRO_PAMPA", "PYMES", Direction.BUY, "30000", "1575", d0, settleOld);
        platform.apply(wrong, Action.CANCEL); // cargada por error: se cancela
        endOfDay();
        endOfDay(); // liquida lo de hace dos dias y deja la fecha en hoy

        // ---- hoy ----
        LocalDate settle = addBusinessDays(valDate, 2);
        verify(seed(tesoro, "BANCO_CORRESPONSAL", "TESORERIA", Direction.SELL, "20000", "99.10", valDate, settle));
        verify(seed(energia, "BANCO_CORRESPONSAL", "TESORERIA", Direction.BUY, "250000", "97.75", valDate, settle));
        verify(seed(FXSpot.parse("USD/ARS"), "IMPORTADORA_DEL_SUR", "PYMES", Direction.BUY, "250000", "1450", valDate, settle));
        verify(seed(FXSpot.parse("EUR/USD"), "EXPORTADORA_PATAGONIA", "PYMES", Direction.BUY, "50000", "1.09", valDate, settle));
        long amended = seed(FXSpot.parse("USD/ARS"), "TALLER_METALURGICO", "PYMES", Direction.BUY, "50000", "1450", valDate, settle);
        verify(amended);
        platform.amend(amended, new BigDecimal("60000"), new BigDecimal("1452"), settle); // se corrige el monto
        verify(amended);
        // la frena CheckLimit (exposicion del importador): queda PENDING para mostrar el rechazo
        verify(seed(FXSpot.parse("USD/ARS"), "IMPORTADORA_DEL_SUR", "PYMES", Direction.BUY, "400000", "1450", valDate, settle));
        seed(FXSpot.parse("USD/ARS"), "EXPORTADORA_PATAGONIA", "PYMES", Direction.SELL, "80000", "1445", valDate, settle);
        seed(provincia, "PANADERIA_LA_ESPIGA", "PYMES", Direction.SELL, "2000000", "100.50", valDate, settle);
    }

    private long seed(Product product, String cpty, String book, Direction dir, String quantity, String price,
                      LocalDate tradeDate, LocalDate settleDate) {
        WorkflowResult r = platform.enter(new Trade(product, cpty, book, dir, new BigDecimal(quantity),
                new BigDecimal(price), tradeDate, settleDate));
        if (!r.accepted()) {
            throw new IllegalStateException("Operacion de ejemplo rechazada: " + r.messages());
        }
        return r.trade().getId();
    }

    private void verify(long id) {
        platform.apply(id, Action.VERIFY);
    }

    private Bond bond(String isin) {
        return platform.services().reference().findBond(isin)
                .orElseThrow(() -> new IllegalStateException("Falta el bono " + isin + " en refdata.sql"));
    }

    static LocalDate businessDay(LocalDate d) {
        LocalDate x = d;
        while (x.getDayOfWeek() == DayOfWeek.SATURDAY || x.getDayOfWeek() == DayOfWeek.SUNDAY) {
            x = x.plusDays(1);
        }
        return x;
    }

    /** Suma (o resta, con dias negativos) dias habiles, salteando sabados y domingos. */
    static LocalDate addBusinessDays(LocalDate d, int days) {
        LocalDate x = d;
        int step = days < 0 ? -1 : 1;
        int moved = 0;
        while (moved < Math.abs(days)) {
            x = x.plusDays(step);
            if (x.getDayOfWeek() != DayOfWeek.SATURDAY && x.getDayOfWeek() != DayOfWeek.SUNDAY) {
                moved++;
            }
        }
        return x;
    }

    /** Para que un 404 no dependa de un mensaje: la API traduce esta excepcion. */
    static NoSuchElementException notFound() {
        return new NoSuchElementException("No existe");
    }
}
