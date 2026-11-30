package minicalypso.core;

import minicalypso.core.bo.Transfer;
import minicalypso.core.domain.Action;
import minicalypso.core.extension.DomainValues;
import minicalypso.core.persistence.PostingDao.AccountBalance;
import minicalypso.core.scheduling.TaskResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchedulerTest {
    private Platform p;

    @BeforeEach
    void start() {
        p = Platform.start();
    }

    @AfterEach
    void stop() {
        p.close();
    }

    @Test
    void endOfDaySettlesOnlyWhatIsDueAndBooksTheCash() {
        long id = p.enter(TestTrades.bondBuy(p)).trade().getId();
        p.apply(id, Action.VERIFY);

        TaskResult before = p.runTask("EndOfDay", TestTrades.SETTLE_DATE.minusDays(1));
        assertTrue(before.lines().get(0).startsWith("0 transferencias"));

        TaskResult onDate = p.runTask("EndOfDay", TestTrades.SETTLE_DATE);
        assertTrue(onDate.success());
        assertTrue(onDate.lines().get(0).startsWith("2 transferencias"));
        assertTrue(p.services().transfers().findByTrade(id).stream().allMatch(t -> t.getStatus() == Transfer.Status.SETTLED));

        // el pago cancela la cuenta transitoria: queda en cero
        AccountBalance pending = p.services().postings().trialBalance().stream()
                .filter(b -> b.account().equals("LIQUIDACIONES_PENDIENTES") && b.currency().equals("USD"))
                .findFirst().orElseThrow();
        assertEquals(0, pending.balance().compareTo(BigDecimal.ZERO));
        AccountBalance bank = p.services().postings().trialBalance().stream()
                .filter(b -> b.account().equals("BANCO_USD")).findFirst().orElseThrow();
        assertEquals(0, bank.balance().compareTo(new BigDecimal("-98500.00")));
    }

    @Test
    void positionReport() {
        long id = p.enter(TestTrades.bondBuy(p)).trade().getId();
        p.apply(id, Action.VERIFY);
        TaskResult r = p.runTask("PositionReport", TestTrades.TRADE_DATE);
        assertEquals(List.of("TESORERIA Bond AR0000000001: 100000.00"), r.lines());
    }

    @Test
    void runAllRunsConfiguredTasksInOrderAndRecordsThem() {
        List<TaskResult> results = p.runScheduledTasks(TestTrades.SETTLE_DATE);
        assertEquals(List.of("EndOfDay", "PositionReport"), results.stream().map(TaskResult::taskName).toList());
        assertEquals(2, p.services().taskExecutions().findAll().size());
    }

    @Test
    void onlyConfiguredTasksCanRun() {
        TaskResult r = p.runTask("Hacker", TestTrades.TRADE_DATE);
        assertFalse(r.success());
        assertTrue(r.lines().get(0).contains("no esta configurada"));
    }

    @Test
    void attributesAreValidatedAndErrorsDoNotEscape() {
        p.close();
        DomainValues dv = DomainValues.load().with("scheduled.tasks", "EndOfDay,NeedsFile");
        p = Platform.start(dv);
        TaskResult missing = p.runTask("NeedsFile", TestTrades.TRADE_DATE);
        assertFalse(missing.success());
        assertEquals("Faltan atributos: FILE", missing.lines().get(0));

        p.close();
        p = Platform.start(dv.with("task.NeedsFile.FILE", "x.txt"));
        TaskResult failed = p.runTask("NeedsFile", TestTrades.TRADE_DATE);
        assertFalse(failed.success());
        assertTrue(failed.lines().get(0).contains("fallo a proposito"));
    }
}
