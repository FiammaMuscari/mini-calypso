package minicalypso.core.engine;

import minicalypso.core.Services;
import minicalypso.core.accounting.AccountingContext;
import minicalypso.core.accounting.AccountingRule;
import minicalypso.core.bo.Posting;
import minicalypso.core.domain.TradeStatus;
import minicalypso.core.event.PSEvent;
import minicalypso.core.event.TradeEvent;
import minicalypso.core.extension.Area;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Genera asientos aplicando las reglas contables configuradas en
 * "accounting.rules" a cada evento. Si un trade verificado se corrige o se
 * cancela, revierte sus asientos (contraasientos): nunca se borra un asiento.
 */
public class AccountingEngine implements Engine {
    private Services services;
    private final Map<String, AccountingRule> rules = new LinkedHashMap<>();

    @Override
    public String getName() {
        return "AccountingEngine";
    }

    @Override
    public void start(Services services) {
        this.services = services;
        for (String name : services.domainValues().list("accounting.rules")) {
            rules.put(name, services.extensions().newInstance(Area.ACCOUNTING, name, AccountingRule.class));
        }
        services.eventBus().subscribe(PSEvent.class, getName(), this::onEvent);
    }

    public List<String> ruleNames() {
        return List.copyOf(rules.keySet());
    }

    void onEvent(PSEvent event) {
        if (event instanceof TradeEvent te && te.getOldStatus() == TradeStatus.VERIFIED
                && te.getNewStatus() != TradeStatus.VERIFIED) {
            reverseTrade(te);
        }
        for (Map.Entry<String, AccountingRule> rule : rules.entrySet()) {
            for (Posting p : rule.getValue().generate(event, new AccountingContext(rule.getKey(), services))) {
                validate(p, rule.getKey());
                p.setRuleName(rule.getKey());
                p.setEventId(event.getId());
                p.setEventType(event.getEventType());
                services.postings().save(p);
            }
        }
    }

    private void reverseTrade(TradeEvent te) {
        List<Posting> existing = services.postings().findByTrade(te.getTradeId());
        Set<Long> alreadyReversed = new HashSet<>();
        for (Posting p : existing) {
            if (p.getReversalOf() != null) {
                alreadyReversed.add(p.getReversalOf());
            }
        }
        LocalDate today = te.getTrade().getTradeDate();
        for (Posting p : existing) {
            if (p.getReversalOf() == null && !alreadyReversed.contains(p.getId())) {
                Posting r = p.reversal(today.isAfter(p.getDate()) ? today : p.getDate());
                r.setEventId(te.getId());
                r.setEventType(te.getEventType());
                services.postings().save(r);
            }
        }
    }

    /** Un asiento roto no se guarda: es un error de configuracion de la regla. */
    private static void validate(Posting p, String rule) {
        if (p.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("La regla " + rule + " genero un asiento sin importe");
        }
        if (p.getDebitAccount().equals(p.getCreditAccount())) {
            throw new IllegalStateException("La regla " + rule + " genero un asiento con la misma cuenta al debe y al haber");
        }
    }
}
