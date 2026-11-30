package minicalypso.trading;

import java.time.LocalDate;
import java.util.List;

/** Lo que muestran la interfaz y la API: copias inmutables del estado del book. */
public final class Views {
    private Views() {}

    public record TradeRow(long id, String counterparty, String product, String description, String status,
                           String enteredBy, String approver, Double npvUsd, List<String> actions,
                           boolean needsApproval, List<String> missingSdis) {}

    public record ClientRow(String code, String name, String segment, double limitUsd, double usedUsd,
                            double usagePct, List<String> sdis) {}

    public record TransferRow(long id, long tradeId, String counterparty, String direction, String type,
                              String currency, double amount, LocalDate valueDate, String method, String status) {}

    public record MessageRow(long id, long tradeId, String type, String receiver, String status, String body) {}

    public record PostingRow(long id, LocalDate date, String debit, String credit, String currency, double amount,
                             String description) {}

    public record ScenarioRow(String id, String client, String title, String need, String solution) {}

    public record ActionResult(boolean ok, String message) {}

    public record Dashboard(LocalDate valDate, double usdArs, int liveTrades, int pendingTrades, int pendingPayments,
                            double npvTotalUsd, List<TradeRow> trades, List<ClientRow> clients,
                            List<TransferRow> transfers, List<MessageRow> messages, List<PostingRow> postings,
                            List<ScenarioRow> scenarios, List<String> tasks, List<String> taskInfo, List<String> log) {}
}
