package fr.projet.philo.monitor;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class MonitorControllerTest {

    @Autowired
    MockMvc mvc;

    @BeforeEach
    void reset() throws Exception {
        mvc.perform(post("/api/reset")).andExpect(status().isOk());
    }

    private static String json(String p, String type, long lamport) {
        return """
                {"philosopherId":"%s","type":"%s","lamport":%d,"vectorClock":{"%s":%d},
                 "physicalTime":"2026-01-01T10:00:00Z","forks":[0,1],"details":{}}
                """.formatted(p, type, lamport, p, lamport);
    }

    @Test
    void recoitUnEvenementPuisLeRestitue() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(json("P0", "HUNGRY", 1)))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(json("P0", "HUNGRY", 1)))
                .andExpect(status().isOk()); // doublon

        mvc.perform(get("/api/history")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/philosophers")).andExpect(jsonPath("$[0].id").value("P0"))
                .andExpect(jsonPath("$[0].state").value("HUNGRY"));
        mvc.perform(get("/api/stats")).andExpect(jsonPath("$.events").value(1));
    }

    @Test
    void refuseUnTypeInconnu() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(json("P0", "DANSER", 1)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportsDeTrace() throws Exception {
        mvc.perform(post("/api/events").contentType(MediaType.APPLICATION_JSON).content(json("P1", "EATING", 2)));
        mvc.perform(get("/api/trace.json")).andExpect(jsonPath("$[0].philosopherId").value("P1"));
        mvc.perform(get("/api/trace.csv")).andExpect(content().string(containsString("P1,EATING")));
    }

    @Test
    void pageDuTableauDeBordEstServie() throws Exception {
        // Les ressources statiques n'annoncent pas de charset en MockMvc : on décode explicitement en UTF-8
        String page = mvc.perform(get("/index.html")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        org.assertj.core.api.Assertions.assertThat(page).contains("Dîner des philosophes");
    }
}
