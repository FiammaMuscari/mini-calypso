package minicalypso.core;

import minicalypso.core.extension.Area;
import minicalypso.core.extension.DomainValues;
import minicalypso.core.extension.ExtensionException;
import minicalypso.core.extension.ExtensionLoader;
import minicalypso.core.scheduling.ScheduledTask;
import minicalypso.core.workflow.WorkflowRule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtensionTest {
    private final ExtensionLoader loader = new ExtensionLoader();

    @Test
    void usesTheCoreClassWhenTheBankHasNone() {
        assertEquals(minicalypso.core.workflow.rules.CheckLimitRule.class,
                loader.resolve(Area.WORKFLOW, "CheckLimit", WorkflowRule.class));
    }

    @Test
    void looksInTheBankPackageFirst() {
        assertEquals(customx.workflow.TestOnlyRule.class, loader.resolve(Area.WORKFLOW, "TestOnly", WorkflowRule.class));
        assertEquals("customx.workflow.TestOnlyRule", loader.resolutions().get("WORKFLOW:TestOnly"));
    }

    @Test
    void namingConventionPerArea() {
        assertEquals("customx.accounting.TradeAccountingRule", Area.ACCOUNTING.customClassName("Trade"));
        assertEquals("minicalypso.core.scheduling.tasks.EndOfDayTask", Area.SCHEDULING.coreClassName("EndOfDay"));
    }

    @Test
    void unknownExtensionFailsWithAClearMessage() {
        ExtensionException e = assertThrows(ExtensionException.class,
                () -> loader.resolve(Area.WORKFLOW, "NoExiste", WorkflowRule.class));
        assertTrue(e.getMessage().contains("customx.workflow.NoExisteRule"));
    }

    @Test
    void configurationCannotLoadArbitraryClasses() {
        for (String bad : List.of("java.lang.Runtime", "../Hack", "checkLimit", "", "Check Limit")) {
            assertThrows(ExtensionException.class, () -> loader.resolve(Area.WORKFLOW, bad, WorkflowRule.class), bad);
        }
    }

    @Test
    void classOfTheWrongTypeIsRejected() {
        assertThrows(ExtensionException.class, () -> loader.resolve(Area.WORKFLOW, "CheckLimit", ScheduledTask.class));
    }

    @Test
    void domainValuesParsing() {
        DomainValues dv = DomainValues.load();
        assertEquals(List.of("Transfer", "Accounting"), dv.list("engines"));
        DomainValues changed = dv.with("scheduled.tasks", " EndOfDay , ,PositionReport ");
        assertEquals(List.of("EndOfDay", "PositionReport"), changed.list("scheduled.tasks"));
        Map<String, String> accounts = dv.withPrefix("accounting.Trade.");
        assertEquals("CARTERA_TITULOS/LIQUIDACIONES_PENDIENTES", accounts.get("Bond.BUY"));
        assertEquals("x", dv.get("no.existe", "x"));
    }
}
