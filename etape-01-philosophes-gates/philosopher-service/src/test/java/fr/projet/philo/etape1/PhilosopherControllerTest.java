package fr.projet.philo.etape1;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {"philo.autostart=false", "philo.id=P3"})
@AutoConfigureMockMvc
class PhilosopherControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void exposeEtatPuisPauseEtReprise() throws Exception {
        mvc.perform(get("/api/state")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("P3")).andExpect(jsonPath("$.state").value("THINKING"))
                .andExpect(jsonPath("$.paused").value(false));
        mvc.perform(post("/api/pause")).andExpect(jsonPath("$.paused").value(true));
        mvc.perform(post("/api/resume")).andExpect(jsonPath("$.paused").value(false));
    }
}
