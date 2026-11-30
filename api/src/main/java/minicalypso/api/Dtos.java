package minicalypso.api;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import minicalypso.core.bo.Posting;
import minicalypso.core.bo.Transfer;
import minicalypso.core.domain.Trade;
import minicalypso.core.persistence.EventDao.EventRow;
import minicalypso.core.persistence.PostingDao.AccountBalance;
import minicalypso.core.persistence.TradeDao.Position;
import minicalypso.core.scheduling.TaskResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Lo que entra y sale de la API. Nunca se exponen los objetos del dominio directamente. */
public final class Dtos {
    private Dtos() {}

    /** Alta de un trade. Todo validado: listas cerradas, patrones y rangos. */
    public record NewTradeRequest(
            @NotNull @Pattern(regexp = "Bond|FXSpot", message = "tiene que ser Bond o FXSpot") String productType,
            @NotNull @Pattern(regexp = "[A-Z0-9/]{3,12}", message = "codigo invalido") String productKey,
            @NotNull @Pattern(regexp = "[A-Z_]{3,40}", message = "codigo invalido") String counterparty,
            @NotNull @Pattern(regexp = "[A-Z_]{3,40}", message = "codigo invalido") String book,
            @NotNull @Pattern(regexp = "BUY|SELL", message = "tiene que ser BUY o SELL") String direction,
            @NotNull @DecimalMin(value = "0.01") @DecimalMax(value = "1000000000") @Digits(integer = 10, fraction = 2)
            BigDecimal quantity,
            @NotNull @DecimalMin(value = "0.0001") @DecimalMax(value = "100000") @Digits(integer = 6, fraction = 4)
            BigDecimal price) {}

    public record AmendRequest(
            @NotNull @DecimalMin(value = "0.01") @DecimalMax(value = "1000000000") @Digits(integer = 10, fraction = 2)
            BigDecimal quantity,
            @NotNull @DecimalMin(value = "0.0001") @DecimalMax(value = "100000") @Digits(integer = 6, fraction = 4)
            BigDecimal price) {}

    public record TradeView(long id, int version, String status, String productType, String productKey,
                            String counterparty, String book, String direction, BigDecimal quantity, BigDecimal price,
                            String currency, BigDecimal cashAmount, LocalDate tradeDate, LocalDate settleDate,
                            List<String> actions) {

        static TradeView of(Trade t, List<String> actions) {
            return new TradeView(t.getId(), t.getVersion(), t.getStatus().name(), t.getProduct().getType(),
                    t.getProduct().getKey(), t.getCounterparty(), t.getBook(), t.getDirection().name(),
                    t.getQuantity(), t.getPrice(), t.getCurrency(), t.cashAmount(),
                    t.getTradeDate(), t.getSettleDate(), actions);
        }
    }

    public record TransferView(long id, long tradeId, String type, String direction, String asset, BigDecimal amount,
                               LocalDate valueDate, String status) {
        static TransferView of(Transfer t) {
            return new TransferView(t.getId(), t.getTradeId(), t.getType().name(), t.getDirection().name(), t.getAsset(),
                    t.getAmount(), t.getValueDate(), t.getStatus().name());
        }
    }

    public record PostingView(long id, long tradeId, Long transferId, LocalDate date, String debit, String credit,
                              String currency, BigDecimal amount, String rule, String eventType, Long reversalOf) {
        static PostingView of(Posting p) {
            return new PostingView(p.getId(), p.getTradeId(), p.getTransferId(), p.getDate(), p.getDebitAccount(),
                    p.getCreditAccount(), p.getCurrency(), p.getAmount(), p.getRuleName(), p.getEventType(),
                    p.getReversalOf());
        }
    }

    public record BalanceView(String account, String currency, BigDecimal debit, BigDecimal credit, BigDecimal balance) {
        static BalanceView of(AccountBalance b) {
            return new BalanceView(b.account(), b.currency(), b.debit(), b.credit(), b.balance());
        }
    }

    public record PositionView(String book, String productType, String productKey, BigDecimal quantity) {
        static PositionView of(Position p) {
            return new PositionView(p.book(), p.productType(), p.productKey(), p.quantity());
        }
    }

    public record EventView(long id, String type, long tradeId, String detail) {
        static EventView of(EventRow e) {
            return new EventView(e.id(), e.type(), e.tradeId(), e.detail());
        }
    }

    public record ActionResult(boolean accepted, List<String> messages, TradeView trade, String notice) {}

    public record TradeDetail(TradeView trade, List<TransferView> transfers, List<PostingView> postings,
                              List<String> events) {}

    public record TaskView(String task, boolean success, List<String> lines) {
        static TaskView of(TaskResult r) {
            return new TaskView(r.taskName(), r.success(), r.lines());
        }
    }

    public record EndOfDayResult(LocalDate processedDate, LocalDate newDate, List<TaskView> tasks) {}

    public record Status(LocalDate valDate, int trades, int pending, int verified, int pendingTransfers,
                         int postings, int events, List<String> engines) {}

    public record ExtensionView(String area, String name, String implementation, String origin) {}

    public record ConfigView(List<ExtensionView> extensions, List<Map<String, Object>> workflow,
                             List<String> accountingRules, List<String> scheduledTasks, Map<String, String> limits) {}

    public record Reference(List<Map<String, String>> counterparties, List<Map<String, String>> books,
                            List<Map<String, Object>> products) {}
}
