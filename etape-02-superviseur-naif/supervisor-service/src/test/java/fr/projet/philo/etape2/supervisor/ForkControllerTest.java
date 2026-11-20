package fr.projet.philo.etape2.supervisor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class ForkControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void attribue200PuisRefuse409PuisLibere() throws Exception {
        String body = "{\"philosopherId\":\"P1\"}";
        mvc.perform(get("/api/forks/4")).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/api/forks/4/acquire").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/api/forks/4/acquire").contentType(MediaType.APPLICATION_JSON).content("{\"philosopherId\":\"P2\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/forks/4")).andExpect(jsonPath("$.available").value(false));
        mvc.perform(post("/api/forks/4/release").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        mvc.perform(get("/api/forks/4")).andExpect(jsonPath("$.available").value(true));
    }
}
