package fr.projet.philo.etape3.supervisor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("avec-verrou")
class ForkControllerTest {

    @Autowired
    MockMvc mvc;

    private static String body(String id) {
        return "{\"philosopherId\":\"" + id + "\"}";
    }

    @Test
    void reserveLaPaireEnUneRequetePuisRefuseLeVoisinPuisLibere() throws Exception {
        mvc.perform(post("/api/forks/acquire-pair").contentType(MediaType.APPLICATION_JSON).content(body("P0")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/forks/acquire-pair").contentType(MediaType.APPLICATION_JSON).content(body("P1")))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/forks")).andExpect(jsonPath("$.0").value("P0")).andExpect(jsonPath("$.1").value("P0"));
        mvc.perform(post("/api/forks/release-pair").contentType(MediaType.APPLICATION_JSON).content(body("P0")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/forks/acquire-pair").contentType(MediaType.APPLICATION_JSON).content(body("P1")))
                .andExpect(status().isOk());
    }
}
