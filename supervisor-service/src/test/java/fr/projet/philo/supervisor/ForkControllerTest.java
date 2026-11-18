package fr.projet.philo.supervisor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("locked")
class ForkControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void acquisitionPuisConflitPuisLiberation() throws Exception {
        mvc.perform(get("/forks/0")).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/forks/0/acquire").param("philosopher", "1")).andExpect(status().isOk());
        mvc.perform(post("/forks/0/acquire").param("philosopher", "2")).andExpect(status().isConflict());
        mvc.perform(post("/forks/0/release").param("philosopher", "1")).andExpect(status().isOk());
        mvc.perform(get("/forks/0")).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void paireToutOuRien() throws Exception {
        mvc.perform(post("/forks/acquire-pair").param("philosopher", "1").param("first", "1").param("second", "2"))
                .andExpect(status().isOk());
        mvc.perform(post("/forks/acquire-pair").param("philosopher", "2").param("first", "2").param("second", "3"))
                .andExpect(status().isConflict());
        mvc.perform(get("/forks/3")).andExpect(jsonPath("$.available").value(true));
        mvc.perform(post("/forks/release-pair").param("philosopher", "1").param("first", "1").param("second", "2"));
    }
}
