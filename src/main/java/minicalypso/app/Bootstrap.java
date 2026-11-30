package minicalypso.app;

import minicalypso.core.AppLog;
import minicalypso.core.Status;
import minicalypso.engine.AccountingEngine;
import minicalypso.engine.MessageEngine;
import minicalypso.engine.TransferEngine;
import minicalypso.marketdata.PricingEnv;
import minicalypso.refdata.LegalEntity;
import minicalypso.refdata.SDI;
import minicalypso.service.DSConnection;
import minicalypso.workflow.WorkflowEngine;
import minicalypso.workflow.rule.CheckApprovalTradeRule;
import minicalypso.workflow.rule.CheckCreditLimitTradeRule;
import minicalypso.workflow.rule.CheckSDITradeRule;
import minicalypso.workflow.rule.SetSegmentTradeRule;

import java.time.LocalDate;

/**
 * Arma el "ambiente": datos de referencia, mercado, workflow y engines.
 * En un Calypso real esto ya esta configurado en la base de datos; aca lo
 * creamos al arrancar. TODOS LOS DATOS SON FICTICIOS.
 */
public final class Bootstrap {
    public static final LocalDate START = LocalDate.of(2026, 11, 26);
    public static final double APPROVAL_THRESHOLD_USD = 75_000;

    private Bootstrap() {}

    public static DSConnection setup() {
        return setup(START);
    }

    public static DSConnection setup(LocalDate valDate) {
        AppLog.clear();
        DSConnection ds = DSConnection.reset();
        ds.setValDate(valDate);

        // Mercado (ficticio)
        PricingEnv env = new PricingEnv("PYMES_FICTICIO");
        env.setSpot("ARS", 1050);
        env.setSpot("EUR", 0.92);
        env.setRate("USD", 0.045);
        env.setRate("ARS", 0.32);
        env.setRate("EUR", 0.03);
        ds.setPricingEnv(env);

        // Clientes pyme con su limite de credito en USD
        ds.saveLegalEntity(new LegalEntity("IMPORTADORA_DEL_SUR", "Importadora del Sur SRL", "SME", 200_000));
        ds.saveLegalEntity(new LegalEntity("EXPORTADORA_PATAGONIA", "Exportadora Patagonia SA", "SME", 300_000));
        ds.saveLegalEntity(new LegalEntity("PANADERIA_LA_ESPIGA", "Panaderia La Espiga", "SME", 50_000));
        ds.saveLegalEntity(new LegalEntity("TALLER_METALURGICO", "Taller Metalurgico Norte", "SME", 100_000));
        ds.saveLegalEntity(new LegalEntity("CAFE_EL_PUERTO", "Cafe El Puerto", "SME", 30_000));

        // SDIs: todos operan en pesos; solo importador y exportador tienen SDI en dolares
        for (LegalEntity le : ds.getLegalEntities()) {
            ds.saveSDI(new SDI(le.getCode(), "ARS", "TRANSFERENCIA_LOCAL", "CBU-" + le.getCode()));
        }
        ds.saveSDI(new SDI("IMPORTADORA_DEL_SUR", "USD", "SWIFT", "US-IMPORTADORA_DEL_SUR"));
        ds.saveSDI(new SDI("EXPORTADORA_PATAGONIA", "USD", "SWIFT", "US-EXPORTADORA_PATAGONIA"));

        // Workflow de trades
        WorkflowEngine wf = ds.getWorkflow();
        wf.addTransition(Status.NONE, Status.NEW, Status.PENDING);
        wf.addTransition(Status.PENDING, Status.VERIFY, Status.VERIFIED,
                new CheckSDITradeRule(),
                new CheckApprovalTradeRule(APPROVAL_THRESHOLD_USD),
                new CheckCreditLimitTradeRule(),
                new SetSegmentTradeRule());
        wf.addTransition(Status.VERIFIED, Status.CONFIRM, Status.CONFIRMED);
        wf.addTransition(Status.PENDING, Status.CANCEL, Status.CANCELED);
        wf.addTransition(Status.VERIFIED, Status.CANCEL, Status.CANCELED);
        wf.addTransition(Status.CONFIRMED, Status.CANCEL, Status.CANCELED);
        wf.addTransition(Status.VERIFIED, Status.MATURE, Status.MATURED);
        wf.addTransition(Status.CONFIRMED, Status.MATURE, Status.MATURED);

        // Engines
        new TransferEngine().start();
        new MessageEngine().start();
        new AccountingEngine().start();

        AppLog.log("Bootstrap", "Ambiente listo. Fecha valor " + valDate);
        return ds;
    }
}
