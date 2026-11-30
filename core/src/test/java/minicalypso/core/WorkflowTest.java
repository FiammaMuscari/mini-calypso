package minicalypso.core;

import minicalypso.core.domain.Action;
import minicalypso.core.domain.Direction;
import minicalypso.core.domain.Trade;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.workflow.WorkflowResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkflowTest {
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
    void newTradeIsPendingAndSaved() {
        WorkflowResult r = p.enter(TestTrades.bondBuy(p));
        assertTrue(r.accepted(), r.messages().toString());
        Trade saved = p.find(r.trade().getId());
        assertEquals(TradeStatus.PENDING, saved.getStatus());
        assertEquals(1, saved.getVersion());
        assertEquals(0, new BigDecimal("98500.00").compareTo(saved.cashAmount()));
    }

    @Test
    void fullLifecycle() {
        long id = p.enter(TestTrades.bondBuy(p)).trade().getId();
        assertEquals(TradeStatus.VERIFIED, p.apply(id, Action.VERIFY).trade().getStatus());
        WorkflowResult amended = p.amend(id, new BigDecimal("50000"), new BigDecimal("99"), TestTrades.SETTLE_DATE);
        assertTrue(amended.accepted());
        assertEquals(TradeStatus.PENDING, amended.trade().getStatus());
        assertEquals(TradeStatus.VERIFIED, p.apply(id, Action.VERIFY).trade().getStatus());
        WorkflowResult canceled = p.apply(id, Action.CANCEL);
        assertEquals(TradeStatus.CANCELED, canceled.trade().getStatus());
        assertEquals(5, p.find(id).getVersion());
        assertEquals(0, new BigDecimal("50000").compareTo(p.find(id).getQuantity()));
    }

    @Test
    void actionNotAllowedFromCurrentStatusIsRejected() {
        long id = p.enter(TestTrades.bondBuy(p)).trade().getId();
        p.apply(id, Action.CANCEL);
        WorkflowResult r = p.apply(id, Action.VERIFY);
        assertFalse(r.accepted());
        assertTrue(r.messages().get(0).contains("no esta permitida desde CANCELED"));
        assertEquals(TradeStatus.CANCELED, p.find(id).getStatus());
    }

    @Test
    void failedRuleRejectsAndNothingIsSaved() {
        Trade t = new Trade(TestTrades.bondBuy(p).getProduct(), "NO_EXISTE", "TESORERIA", Direction.BUY,
                new BigDecimal("1000"), new BigDecimal("100"), TestTrades.TRADE_DATE, TestTrades.SETTLE_DATE);
        WorkflowResult r = p.enter(t);
        assertFalse(r.accepted());
        assertTrue(r.messages().stream().anyMatch(m -> m.startsWith("CheckCounterparty")));
        assertTrue(p.services().trades().findAll().isEmpty());
    }

    @Test
    void everyFailedRuleIsReported() {
        Trade t = new Trade(TestTrades.bondBuy(p).getProduct(), "BANCO_CORRESPONSAL", "TESORERIA", Direction.BUY,
                BigDecimal.ZERO, new BigDecimal("100"), TestTrades.TRADE_DATE, LocalDate.of(2026, 12, 5));
        WorkflowResult r = p.enter(t);
        assertFalse(r.accepted());
        assertTrue(r.messages().stream().anyMatch(m -> m.startsWith("CheckAmounts")));
        assertTrue(r.messages().stream().anyMatch(m -> m.contains("sabado")));
    }

    @Test
    void settlementBeforeTradeDateIsRejected() {
        Trade t = new Trade(TestTrades.bondBuy(p).getProduct(), "BANCO_CORRESPONSAL", "TESORERIA", Direction.BUY,
                new BigDecimal("1000"), new BigDecimal("100"), TestTrades.TRADE_DATE, TestTrades.TRADE_DATE.minusDays(3));
        assertFalse(p.enter(t).accepted());
    }

    @Test
    void transitionsComeFromConfiguration() {
        assertTrue(p.workflow().find(TradeStatus.PENDING, Action.VERIFY).isPresent());
        assertTrue(p.workflow().find(TradeStatus.CANCELED, Action.AMEND).isEmpty());
        assertEquals(java.util.List.of("CheckAmounts", "CheckCounterparty", "CheckSettleDate", "CheckLimit"),
                p.workflow().find(TradeStatus.PENDING, Action.VERIFY).get().rules());
    }
}
