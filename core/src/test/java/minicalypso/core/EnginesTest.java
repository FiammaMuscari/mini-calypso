package minicalypso.core;

import minicalypso.core.bo.Posting;
import minicalypso.core.bo.Transfer;
import minicalypso.core.domain.Action;
import minicalypso.core.domain.SettlementFlow.FlowDirection;
import minicalypso.core.domain.SettlementFlow.FlowType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnginesTest {
    private Platform p;

    @BeforeEach
    void start() {
        p = Platform.start();
    }

    @AfterEach
    void stop() {
        p.close();
    }

    private long verified(minicalypso.core.domain.Trade t) {
        long id = p.enter(t).trade().getId();
        assertTrue(p.apply(id, Action.VERIFY).accepted());
        return id;
    }

    @Test
    void pendingTradesDoNotGenerateTransfers() {
        long id = p.enter(TestTrades.bondBuy(p)).trade().getId();
        assertTrue(p.services().transfers().findByTrade(id).isEmpty());
        assertTrue(p.services().postings().findByTrade(id).isEmpty());
    }

    @Test
    void bondPurchaseMovesSecuritiesAndCash() {
        long id = verified(TestTrades.bondBuy(p));
        List<Transfer> x = p.services().transfers().findByTrade(id);
        assertEquals(2, x.size());
        Transfer sec = x.stream().filter(t -> t.getType() == FlowType.SECURITY).findFirst().orElseThrow();
        Transfer cash = x.stream().filter(t -> t.getType() == FlowType.CASH).findFirst().orElseThrow();
        assertEquals(FlowDirection.RECEIVE, sec.getDirection());
        assertEquals(TestTrades.ISIN, sec.getAsset());
        assertEquals(0, new BigDecimal("100000").compareTo(sec.getAmount()));
        assertEquals(FlowDirection.PAY, cash.getDirection());
        assertEquals("USD", cash.getAsset());
        assertEquals(0, new BigDecimal("98500.00").compareTo(cash.getAmount()));
        assertEquals(TestTrades.SETTLE_DATE, cash.getValueDate());
    }

    @Test
    void fxPurchaseReceivesDollarsAndPaysPesos() {
        long id = verified(TestTrades.fxBuy("1000", "1050"));
        List<Transfer> x = p.services().transfers().findByTrade(id);
        assertEquals(2, x.size());
        assertTrue(x.stream().anyMatch(t -> t.getDirection() == FlowDirection.RECEIVE && t.getAsset().equals("USD")
                && t.getAmount().compareTo(new BigDecimal("1000")) == 0));
        assertTrue(x.stream().anyMatch(t -> t.getDirection() == FlowDirection.PAY && t.getAsset().equals("ARS")
                && t.getAmount().compareTo(new BigDecimal("1050000")) == 0));
    }

    @Test
    void verificationPostsTheCommitmentWithConfiguredAccounts() {
        long id = verified(TestTrades.bondBuy(p));
        List<Posting> ps = p.services().postings().findByTrade(id);
        assertEquals(1, ps.size());
        Posting posting = ps.get(0);
        assertEquals("CARTERA_TITULOS", posting.getDebitAccount());
        assertEquals("LIQUIDACIONES_PENDIENTES", posting.getCreditAccount());
        assertEquals("USD", posting.getCurrency());
        assertEquals(0, new BigDecimal("98500.00").compareTo(posting.getAmount()));
        assertEquals("Trade", posting.getRuleName());
        assertEquals("PSEventTrade", posting.getEventType());
    }

    @Test
    void cancelingReversesPostingsAndCancelsTransfers() {
        long id = verified(TestTrades.bondBuy(p));
        assertTrue(p.apply(id, Action.CANCEL).accepted());
        assertTrue(p.services().transfers().findByTrade(id).stream().allMatch(t -> t.getStatus() == Transfer.Status.CANCELED));
        List<Posting> ps = p.services().postings().findByTrade(id);
        assertEquals(2, ps.size());
        Posting original = ps.get(0);
        Posting reversal = ps.get(1);
        assertEquals(original.getId(), reversal.getReversalOf());
        assertEquals(original.getDebitAccount(), reversal.getCreditAccount());
        assertEquals(original.getCreditAccount(), reversal.getDebitAccount());
    }

    @Test
    void amendingAVerifiedTradeRegeneratesEverything() {
        long id = verified(TestTrades.bondBuy(p));
        p.amend(id, new BigDecimal("50000"), new BigDecimal("98.50"), TestTrades.SETTLE_DATE);
        assertTrue(p.apply(id, Action.VERIFY).accepted());
        List<Transfer> x = p.services().transfers().findByTrade(id);
        assertEquals(2, x.stream().filter(t -> t.getStatus() == Transfer.Status.CANCELED).count());
        assertEquals(2, x.stream().filter(t -> t.getStatus() == Transfer.Status.PENDING).count());
        // asiento original, su reversa y el nuevo por 49.250
        List<Posting> ps = p.services().postings().findByTrade(id);
        assertEquals(3, ps.size());
        assertEquals(0, new BigDecimal("49250.00").compareTo(ps.get(2).getAmount()));
    }

    @Test
    void everyEventIsRecorded() {
        long id = verified(TestTrades.bondBuy(p));
        List<String> events = p.services().events().findByTrade(id);
        assertTrue(events.get(0).contains("NEW: NONE -> PENDING"), events.toString());
        assertTrue(events.get(1).contains("VERIFY: PENDING -> VERIFIED"), events.toString());
        assertEquals(2, events.stream().filter(e -> e.startsWith("PSEventTransfer")).count());
        assertEquals(List.of("TransferEngine", "AccountingEngine"), p.engineNames());
    }
}
