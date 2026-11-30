package customx.scheduling;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeCsvReportTaskTest {

    @Test
    void textFieldsAreSafeForSpreadsheets() {
        assertEquals("PYMES", TradeCsvReportTask.text("PYMES"));
        assertEquals("\"Banco, SA\"", TradeCsvReportTask.text("Banco, SA"));
        assertEquals("\"dice \"\"hola\"\"\"", TradeCsvReportTask.text("dice \"hola\""));
        assertEquals("'=HYPERLINK(1)", TradeCsvReportTask.text("=HYPERLINK(1)"));
        assertEquals("'@SUM(A1)", TradeCsvReportTask.text("@SUM(A1)"));
        assertEquals("", TradeCsvReportTask.text(null));
    }
}
