package minicalypso.service;

import minicalypso.bo.BOMessage;
import minicalypso.bo.BOPosting;
import minicalypso.bo.BOTransfer;
import minicalypso.core.Status;
import minicalypso.core.Trade;
import minicalypso.event.EventServer;
import minicalypso.event.PSEventTrade;
import minicalypso.event.PSEventTransfer;
import minicalypso.marketdata.PricingEnv;
import minicalypso.refdata.LegalEntity;
import minicalypso.refdata.SDI;
import minicalypso.workflow.WorkflowEngine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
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
 *     DSConnection.getDefault().getRemoteReferenceData().getLegalEntity(...);
 *
 * El Data Server real guarda todo en una base de datos (Oracle, SQL Server, Sybase).
 * Aca guardamos en memoria, pero la idea es la misma: guardar un trade
 * pasa por el workflow y despues publica un evento.
 */
public class DSConnection {
    private static DSConnection current = new DSConnection();

    public static DSConnection getDefault() { return current; }

    /** Empieza de cero (lo usa el boton "Reiniciar" y los tests). */
    public static DSConnection reset() {
        current = new DSConnection();
        return current;
    }

    private final EventServer eventServer = new EventServer();
    private final WorkflowEngine workflow = new WorkflowEngine();

    private final Map<Long, Trade> trades = new LinkedHashMap<>();
    private final Map<String, LegalEntity> legalEntities = new LinkedHashMap<>();
    private final List<SDI> sdis = new ArrayList<>();
    private final Map<Long, BOTransfer> transfers = new LinkedHashMap<>();
    private final List<BOMessage> messages = new ArrayList<>();
    private final List<BOPosting> postings = new ArrayList<>();
    private final Map<Long, Map<String, Double>> measures = new LinkedHashMap<>();
    private PricingEnv pricingEnv = new PricingEnv("DEFAULT");
    private LocalDate valDate = LocalDate.now();
    private long nextTradeId = 1000;
    private long nextId = 1;

    private DSConnection() {}

    public EventServer getEventServer() { return eventServer; }
    public WorkflowEngine getWorkflow() { return workflow; }
    public PricingEnv getPricingEnv() { return pricingEnv; }
    public void setPricingEnv(PricingEnv env) { this.pricingEnv = env; }
    public LocalDate getValDate() { return valDate; }
    public void setValDate(LocalDate date) { this.valDate = date; }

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
        eventServer.publish(new PSEventTrade(trade, action));
        return true;
    }

    /** Igual que saveTrade pero devuelve la lista de errores (vacia = todo bien). */
    public List<String> applyAction(Trade trade, String action) {
        List<String> errors = new ArrayList<>();
        saveTrade(trade, action, errors);
        return errors;
    }

    public Trade getTrade(long id) { return trades.get(id); }

    public List<Trade> getTrades() { return new ArrayList<>(trades.values()); }

    /**
     * Exposicion de credito en USD: suma de nominales de los trades vivos con riesgo.
     * (Simplificado: un banco real usa la exposicion potencial futura, no el nominal.)
     */
    public double exposureUsd(String counterparty) {
        return trades.values().stream()
                .filter(t -> t.getCounterparty().equals(counterparty))
                .filter(t -> Status.isLive(t.getStatus()))
                .filter(t -> t.getProduct().hasCreditRisk())
                .mapToDouble(t -> pricingEnv.toUsd(t.getNotional(), t.getCurrency()))
                .sum();
    }

    // ---------- "RemoteReferenceData" ----------

    public void saveLegalEntity(LegalEntity le) { legalEntities.put(le.getCode(), le); }

    public LegalEntity getLegalEntity(String code) { return legalEntities.get(code); }

    public List<LegalEntity> getLegalEntities() { return new ArrayList<>(legalEntities.values()); }

    public void saveSDI(SDI sdi) { sdis.add(sdi); }

    public List<SDI> getSDIs() { return Collections.unmodifiableList(sdis); }

    public Optional<SDI> findSDI(String counterparty, String currency) {
        return sdis.stream()
                .filter(s -> s.getCounterparty().equals(counterparty) && s.getCurrency().equals(currency))
                .findFirst();
    }

    // ---------- "RemoteBO" ----------

    /** Crea o actualiza un transfer y publica PSEventTransfer. */
    public void saveTransfer(BOTransfer t) {
        if (t.getId() == 0) {
            t.setId(nextId++);
        }
        transfers.put(t.getId(), t);
        eventServer.publish(new PSEventTransfer(t));
    }

    public List<BOTransfer> getTransfers(long tradeId) {
        return transfers.values().stream().filter(t -> t.getTradeId() == tradeId).collect(Collectors.toList());
    }

    public List<BOTransfer> getAllTransfers() { return new ArrayList<>(transfers.values()); }

    public void saveMessage(BOMessage m) {
        if (m.getId() == 0) {
            m.setId(nextId++);
        }
        if (!messages.contains(m)) {
            messages.add(m);
        }
    }

    public List<BOMessage> getAllMessages() { return new ArrayList<>(messages); }

    public void savePosting(BOPosting p) {
        p.setId(nextId++);
        postings.add(p);
    }

    public List<BOPosting> getPostings() { return new ArrayList<>(postings); }

    // ---------- "RemoteMarketData" / resultados de valuacion ----------

    public void saveMeasures(long tradeId, Map<String, Double> values) { measures.put(tradeId, values); }

    public Map<String, Double> getMeasures(long tradeId) {
        Map<String, Double> m = measures.get(tradeId);
        return m == null ? Collections.<String, Double>emptyMap() : m;
    }
}
