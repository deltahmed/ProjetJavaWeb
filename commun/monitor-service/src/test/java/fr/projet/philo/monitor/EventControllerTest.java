package fr.projet.philo.monitor;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class EventControllerTest {

    @Autowired
    MockMvc mvc;

    private static String json(int id, String type, long lamport) {
        return """
                {"philosopherId":%d,"type":"%s","lamport":%d,"wallClock":"2026-01-01T10:00:00Z"}
                """.formatted(id, type, lamport);
    }

    @Test
    void recoitUnEvenementPuisLeRestitueDansHistoryEtState() throws Exception {
        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json(42, "HUNGRY", 1)))
                .andExpect(status().isCreated());
        // même événement renvoyé : 200 (doublon), pas de duplication
        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json(42, "HUNGRY", 1)))
                .andExpect(status().isOk());

        mvc.perform(get("/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.philosopherId==42)].type").value("HUNGRY"));
        mvc.perform(get("/api/state"))
                .andExpect(jsonPath("$.42.state").value("HUNGRY"));
    }

    @Test
    void refuseUnTypeInconnu() throws Exception {
        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json(43, "DANCING", 1)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tableauDeBordAfficheLesPhilosophes() throws Exception {
        mvc.perform(post("/events").contentType(MediaType.APPLICATION_JSON).content(json(44, "EATING", 2)));
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("P44")));
    }
}
