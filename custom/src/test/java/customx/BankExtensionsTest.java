package customx;

import customx.scheduling.TradeCsvReportTaskTestSupport;
import minicalypso.core.Platform;
import minicalypso.core.bo.Posting;
import minicalypso.core.domain.Action;
import minicalypso.core.domain.Bond;
import minicalypso.core.domain.Direction;
import minicalypso.core.domain.FXSpot;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.extension.Area;
import minicalypso.core.extension.DomainValues;
import minicalypso.core.scheduling.ScheduledTask;
import minicalypso.core.workflow.WorkflowResult;
import minicalypso.core.workflow.WorkflowRule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Las extensiones del banco, usadas a traves de la plataforma (sin tocar el core). */
class BankExtensionsTest {
    static final LocalDate TRADE_DATE = LocalDate.of(2026, 11, 30);
    static final LocalDate SETTLE_DATE = LocalDate.of(2026, 12, 2);

    private Platform p;

    @BeforeEach
    void start() {
        p = Platform.start();
    }

    @AfterEach
    void stop() {
        p.close();
    }

    private Trade fx(String usd) {
        return new Trade(new FXSpot("USD", "ARS"), "IMPORTADORA_DEL_SUR", "PYMES", Direction.BUY,
                new BigDecimal(usd), new BigDecimal("1050"), TRADE_DATE, SETTLE_DATE);
    }

    private Trade bond(String nominal, Direction direction) {
        Bond b = p.services().reference().findBond("AR0000000001").orElseThrow();
        return new Trade(b, "BANCO_CORRESPONSAL", "TESORERIA", direction, new BigDecimal(nominal),
                new BigDecimal("98.50"), TRADE_DATE, SETTLE_DATE);
    }

    // ---------- mecanismo de extension ----------

    @Test
    void theBankClassReplacesTheCoreOne() {
        assertEquals(customx.workflow.CheckLimitRule.class,
                p.extensions().resolve(Area.WORKFLOW, "CheckLimit", WorkflowRule.class));
        assertEquals(customx.scheduling.TradeCsvReportTask.class,
                p.extensions().resolve(Area.SCHEDULING, "TradeCsvReport", ScheduledTask.class));
        // lo que el banco no reescribe sigue saliendo del core
        assertEquals(minicalypso.core.workflow.rules.CheckSettleDateRule.class,
                p.extensions().resolve(Area.WORKFLOW, "CheckSettleDate", WorkflowRule.class));
    }

    @Test
    void bankDomainValuesOverrideTheCoreOnes() {
        DomainValues dv = p.services().domainValues();
        assertEquals(List.of("Trade", "BondAccruedInterest"), dv.list("accounting.rules"));
        assertEquals(List.of("EndOfDay", "PositionReport", "TradeCsvReport"), dv.list("scheduled.tasks"));
        // y lo que el banco no pisa queda como en el core
        assertEquals(List.of("Transfer", "Accounting"), dv.list("engines"));
    }

    // ---------- regla de limite ----------

    @Test
    void checkLimitBlocksTradesOverTheLimit() {
        long small = p.enter(fx("250000")).trade().getId();
        assertTrue(p.apply(small, Action.VERIFY).accepted());

        long big = p.enter(fx("2000000")).trade().getId();
        WorkflowResult r = p.apply(big, Action.VERIFY);
        assertFalse(r.accepted());
        assertTrue(r.messages().get(0).startsWith("CheckLimit: la exposicion con IMPORTADORA_DEL_SUR en ARS"));
        assertEquals(TradeStatus.PENDING, p.find(big).getStatus());
        assertTrue(p.services().transfers().findByTrade(big).isEmpty());

        // corregido a un monto que entra en el limite, pasa
        p.amend(big, new BigDecimal("500000"), new BigDecimal("1050"), SETTLE_DATE);
        assertTrue(p.apply(big, Action.VERIFY).accepted());
    }

    @Test
    void checkLimitRejectsCurrenciesWithoutALimit() {
        p.close();
        p = Platform.start(DomainValues.load().with("rule.CheckLimit.MAX_EXPOSURE.ARS", ""));
        long id = p.enter(fx("1000")).trade().getId();
        WorkflowResult r = p.apply(id, Action.VERIFY);
        assertFalse(r.accepted());
        assertEquals("CheckLimit: no hay limite configurado en ARS", r.messages().get(0));
    }

    // ---------- regla contable propia ----------

    @Test
    void bondPurchaseAlsoPostsAccruedInterest() {
        long id = p.enter(bond("100000", Direction.BUY)).trade().getId();
        p.apply(id, Action.VERIFY);
        List<Posting> ps = p.services().postings().findByTrade(id);
        assertEquals(2, ps.size());
        Posting accrued = ps.stream().filter(x -> x.getRuleName().equals("BondAccruedInterest")).findFirst().orElseThrow();
        // 100.000 x 5% x 146 dias (09/07 al 02/12) / 365 = 2.000
        assertEquals(0, new BigDecimal("2000.00").compareTo(accrued.getAmount()));
        assertEquals("INTERESES_CORRIDOS_A_COBRAR", accrued.getDebitAccount());
        assertEquals("LIQUIDACIONES_PENDIENTES", accrued.getCreditAccount());
    }

    @Test
    void fxTradesDoNotPostAccruedInterest() {
        long id = p.enter(fx("1000")).trade().getId();
        p.apply(id, Action.VERIFY);
        assertTrue(p.services().postings().findByTrade(id).stream()
                .noneMatch(x -> x.getRuleName().equals("BondAccruedInterest")));
    }

    // ---------- tarea CSV ----------

    @Test
    void csvReportExportsTrades(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("salida/trades.csv");
        p.close();
        p = Platform.start(DomainValues.load().with("task.TradeCsvReport.OUTPUT_FILE", file.toString()));
        long id = p.enter(bond("100000", Direction.BUY)).trade().getId();
        p.apply(id, Action.VERIFY);
        p.enter(fx("1000"));

        var result = p.runTask("TradeCsvReport", SETTLE_DATE);
        assertTrue(result.success(), result.summary());
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        assertEquals(3, lines.size());
        assertEquals(TradeCsvReportTaskTestSupport.header(), lines.get(0));
        assertTrue(lines.get(1).startsWith("2026-12-02," + id + ",2,VERIFIED,Bond,AR0000000001,BANCO_CORRESPONSAL"));
        assertTrue(lines.get(1).endsWith(",98500.00,2026-11-30,2026-12-02"));
    }

    @Test
    void csvReportOnlyIncludesConfiguredStatuses(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("trades.csv");
        p.close();
        p = Platform.start(DomainValues.load().with("task.TradeCsvReport.OUTPUT_FILE", file.toString())
                .with("task.TradeCsvReport.STATUSES", "VERIFIED"));
        long id = p.enter(bond("100000", Direction.BUY)).trade().getId();
        p.apply(id, Action.VERIFY);
        p.enter(fx("1000"));
        p.runTask("TradeCsvReport", SETTLE_DATE);
        assertEquals(2, Files.readAllLines(file).size());
    }

    // ---------- demo ----------

    @Test
    void demoRunsEndToEnd() {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        DemoMain.run(new PrintStream(buf, true, StandardCharsets.UTF_8));
        String out = buf.toString(StandardCharsets.UTF_8);
        assertTrue(out.contains("WORKFLOW:CheckLimit -> customx.workflow.CheckLimitRule"), out);
        assertTrue(out.contains("RECHAZADO"), out);
        assertTrue(out.contains("TradeCsvReport -> OK"), out);
    }
}
