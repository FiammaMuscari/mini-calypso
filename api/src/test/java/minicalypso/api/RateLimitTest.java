package minicalypso.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"minicalypso.rate.writes-per-minute=3", "minicalypso.seed=false"})
@AutoConfigureMockMvc
class RateLimitTest {

    @Autowired MockMvc mvc;

    @Test
    void tooManyWritesPerMinuteAreRejected() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/end-of-day").contentType(MediaType.APPLICATION_JSON).content("{}")
                    .header("X-Forwarded-For", "203.0.113.7")).andExpect(status().isOk());
        }
        mvc.perform(post("/api/end-of-day").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("X-Forwarded-For", "203.0.113.7"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));
        // otro cliente no se ve afectado
        mvc.perform(post("/api/end-of-day").contentType(MediaType.APPLICATION_JSON).content("{}")
                .header("X-Forwarded-For", "198.51.100.9")).andExpect(status().isOk());
    }

    @Test
    void inventingIpsInTheHeaderDoesNotBypassTheLimit() throws Exception {
        // el atacante pone una IP falsa distinta adelante; el proxy agrega la real al final
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/end-of-day").contentType(MediaType.APPLICATION_JSON).content("{}")
                    .header("X-Forwarded-For", "10.0.0." + i + ", 192.0.2.50")).andExpect(status().isOk());
        }
        mvc.perform(post("/api/end-of-day").contentType(MediaType.APPLICATION_JSON).content("{}")
                        .header("X-Forwarded-For", "10.9.9.9, 192.0.2.50"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void httpsResponsesTellTheBrowserToNeverUseHttp() throws Exception {
        mvc.perform(get("/api/status").header("X-Forwarded-Proto", "https"))
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000; includeSubDomains"));
    }
}
