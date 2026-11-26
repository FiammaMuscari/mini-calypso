package minicalypso.service;

import minicalypso.bo.BOMessage;
import minicalypso.bo.BOTransfer;
import minicalypso.core.Trade;
import minicalypso.event.EventServer;
import minicalypso.event.PSEventTrade;
import minicalypso.refdata.SDI;
import minicalypso.workflow.WorkflowEngine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Conexion al Data Server. En Calypso real: com.calypso.tk.service.DSConnection
 *
 * En cualquier codigo custom de Calypso vas a ver mil veces:
 *     DSConnection.getDefault().getRemoteTrade().saveTrade(trade);
 *     DSConnection.getDefault().getRemoteBO().getBOTransfers(...);
 *     DSConnection.getDefault().getRemoteReferenceData().getSDIs(...);
 *
 * El Data Server real guarda todo en una base de datos (Oracle, SQL Server, Sybase).
 * Aca guardamos en mapas en memoria, pero la idea es la misma: guardar un trade
 * pasa por el workflow y despues publica un evento.
 */
public class DSConnection {
    private static final DSConnection DEFAULT = new DSConnection();

    public static DSConnection getDefault() { return DEFAULT; }

    private final EventServer eventServer = new EventServer();
    private final WorkflowEngine workflow = new WorkflowEngine();

    private final Map<Long, Trade> trades = new LinkedHashMap<>();
    private final List<SDI> sdis = new ArrayList<>();
    private final List<BOTransfer> transfers = new ArrayList<>();
    private final List<BOMessage> messages = new ArrayList<>();
    private long nextTradeId = 1000;

    private DSConnection() {}

    public EventServer getEventServer() { return eventServer; }
    public WorkflowEngine getWorkflow() { return workflow; }

    // ---------- "RemoteTrade" ----------

    /**
     * Aplica una accion al trade (NEW, VERIFY, CANCEL...).
     * Si las reglas del workflow lo permiten, guarda y publica el evento.
     * Devuelve false si una regla rechazo la accion (el trade no cambia).
     */
    public boolean saveTrade(Trade trade, String action, List<String> errors) {
        boolean ok = workflow.apply(trade, action, errors);
        if (!ok) {
            return false;
        }
        if (trade.getId() == 0) {
            trade.setId(nextTradeId++);
        }
        trades.put(trade.getId(), trade);
        eventServer.publish(new PSEventTrade(trade));
        return true;
    }

    public Trade getTrade(long id) { return trades.get(id); }

    public List<Trade> getTrades() { return new ArrayList<>(trades.values()); }

    // ---------- "RemoteReferenceData" ----------

    public void saveSDI(SDI sdi) { sdis.add(sdi); }

    public Optional<SDI> findSDI(String counterparty, String currency) {
        return sdis.stream()
                .filter(s -> s.getCounterparty().equals(counterparty) && s.getCurrency().equals(currency))
                .findFirst();
    }

    // ---------- "RemoteBO" ----------

    public void saveTransfer(BOTransfer t) { transfers.add(t); }

    public void saveMessage(BOMessage m) { messages.add(m); }

    public List<BOTransfer> getTransfers(long tradeId) {
        return transfers.stream().filter(t -> t.getTradeId() == tradeId).collect(Collectors.toList());
    }

    public List<BOTransfer> getAllTransfers() { return new ArrayList<>(transfers); }

    public List<BOMessage> getAllMessages() { return new ArrayList<>(messages); }
}
