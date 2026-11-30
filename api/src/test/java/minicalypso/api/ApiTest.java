package minicalypso.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"minicalypso.rate.reads-per-minute=10000", "minicalypso.rate.writes-per-minute=10000"})
@AutoConfigureMockMvc
class ApiTest {

    @Autowired MockMvc mvc;
    @Autowired BookService book;

    @BeforeEach
    void reset() {
        book.reset();
    }

    private ResultActions postJson(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long enter(String json) throws Exception {
        String body = postJson("/api/trades", json).andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(true)).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.trade.id")).longValue();
    }

    static final String BOND = "{\"productType\":\"Bond\",\"productKey\":\"AR0000000001\",\"counterparty\":\"BANCO_CORRESPONSAL\","
            + "\"book\":\"TESORERIA\",\"direction\":\"BUY\",\"quantity\":50000,\"price\":99.25}";

    static String fx(String usd) {
        return "{\"productType\":\"FXSpot\",\"productKey\":\"USD/ARS\",\"counterparty\":\"EXPORTADORA_PATAGONIA\","
                + "\"book\":\"PYMES\",\"direction\":\"BUY\",\"quantity\":" + usd + ",\"price\":1450}";
    }

    @Test
    void startsWithExampleOperations() throws Exception {
        mvc.perform(get("/api/status")).andExpect(status().isOk())
                .andExpect(jsonPath("$.trades").value(13))
                .andExpect(jsonPath("$.verified").value(9))
                .andExpect(jsonPath("$.pending").value(3))
                .andExpect(jsonPath("$.pendingTransfers", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.engines[0]").value("TransferEngine"));
        // hay historia: transferencias ya liquidadas, una operacion cancelada y una corregida
        mvc.perform(get("/api/transfers")).andExpect(jsonPath("$[*].status").value(hasItem("SETTLED")));
        mvc.perform(get("/api/trades"))
                .andExpect(jsonPath("$[*].status").value(hasItem("CANCELED")))
                .andExpect(jsonPath("$[?(@.counterparty == 'TALLER_METALURGICO')].version").value(hasItem(4)));
        mvc.perform(get("/api/postings")).andExpect(jsonPath("$[*].rule").value(hasItem("BondAccruedInterest")));
    }

    @Test
    void fullLifecycleThroughTheApi() throws Exception {
        long id = enter(BOND);
        postJson("/api/trades/" + id + "/actions/VERIFY", "{}")
                .andExpect(jsonPath("$.accepted").value(true))
                .andExpect(jsonPath("$.trade.status").value("VERIFIED"));
        mvc.perform(get("/api/trades/" + id))
                .andExpect(jsonPath("$.transfers.length()").value(2))
                .andExpect(jsonPath("$.postings.length()", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.postings[0].debit").value("CARTERA_TITULOS"));
        postJson("/api/trades/" + id + "/amend", "{\"quantity\":10000,\"price\":99}")
                .andExpect(jsonPath("$.trade.status").value("PENDING"));
        postJson("/api/trades/" + id + "/actions/CANCEL", "{}")
                .andExpect(jsonPath("$.trade.status").value("CANCELED"));
    }

    @Test
    void bankLimitRuleRejectsThroughTheApi() throws Exception {
        long id = enter(fx("900000"));
        postJson("/api/trades/" + id + "/actions/VERIFY", "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(false))
                .andExpect(jsonPath("$.messages[0]", startsWith("CheckLimit:")));
    }

    @Test
    void endOfDayRunsConfiguredTasksAndMovesTheDate() throws Exception {
        String before = JsonPath.read(mvc.perform(get("/api/status")).andReturn().getResponse().getContentAsString(), "$.valDate");
        postJson("/api/end-of-day", "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$.processedDate").value(before))
                .andExpect(jsonPath("$.tasks[*].task").value(hasItem("TradeCsvReport")))
                .andExpect(jsonPath("$.tasks[2].success").value(true));
    }

    @Test
    void architectureShowsWhichClassesTheBankReplaced() throws Exception {
        String body = mvc.perform(get("/api/config")).andReturn().getResponse().getContentAsString();
        List<String> origin = JsonPath.read(body, "$.extensions[?(@.name == 'CheckLimit')].origin");
        List<String> impl = JsonPath.read(body, "$.extensions[?(@.name == 'CheckSettleDate')].implementation");
        org.junit.jupiter.api.Assertions.assertEquals(List.of("banco"), origin);
        org.junit.jupiter.api.Assertions.assertTrue(impl.get(0).startsWith("minicalypso.core."));
    }

    @Test
    void invalidInputIsRejected() throws Exception {
        postJson("/api/trades", BOND.replace("50000", "-5")).andExpect(status().isBadRequest());
        postJson("/api/trades", BOND.replace("Bond", "Hack")).andExpect(status().isBadRequest());
        postJson("/api/trades", BOND.replace("BANCO_CORRESPONSAL", "<script>")).andExpect(status().isBadRequest());
        postJson("/api/trades", fx("1000").replace("USD/ARS", "XXX/YYY")).andExpect(status().isBadRequest());
        postJson("/api/trades", "{no es json").andExpect(status().isBadRequest());
        postJson("/api/trades/1001/actions/MATURE", "{}").andExpect(status().isBadRequest());
        mvc.perform(get("/api/trades/999999")).andExpect(status().isNotFound());
        mvc.perform(post("/api/trades").contentType(MediaType.APPLICATION_FORM_URLENCODED).content("a=1"))
                .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void unknownCounterpartyIsRejectedByTheWorkflow() throws Exception {
        postJson("/api/trades", BOND.replace("BANCO_CORRESPONSAL", "NO_EXISTE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted").value(false))
                .andExpect(jsonPath("$.messages[0]", startsWith("CheckCounterparty")));
    }

    @Test
    void securityHeadersAndWebPage() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mini Calypso")))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(get("/api/status")).andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void postsFromOtherSitesAndHugeBodiesAreRejected() throws Exception {
        mvc.perform(post("/api/end-of-day").contentType(MediaType.APPLICATION_JSON).content("{}")
                .header("Origin", "https://evil.example")).andExpect(status().isForbidden());
        String huge = "{\"x\":\"" + "a".repeat(SecurityFilter.MAX_BODY_BYTES) + "\"}";
        postJson("/api/trades", huge).andExpect(status().isPayloadTooLarge());
    }

    @Test
    void businessDays() {
        org.junit.jupiter.api.Assertions.assertEquals(java.time.LocalDate.of(2026, 11, 30),
                BookService.businessDay(java.time.LocalDate.of(2026, 11, 28)));
        org.junit.jupiter.api.Assertions.assertEquals(java.time.LocalDate.of(2026, 12, 7),
                BookService.addBusinessDays(java.time.LocalDate.of(2026, 12, 3), 2));
        org.junit.jupiter.api.Assertions.assertEquals(java.time.LocalDate.of(2026, 11, 26),
                BookService.addBusinessDays(java.time.LocalDate.of(2026, 11, 30), -2));
    }
}
