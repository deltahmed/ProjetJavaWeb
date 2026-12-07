package fr.projet.philo.etape33;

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

@SpringBootTest(properties = {"philo.autostart=false", "philo.id=P1", "philo.retransmit-ms=60000"})
@AutoConfigureMockMvc
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class NodeControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void etatInitialLeJetonDeMaFourchetteEstChezMoi() throws Exception {
        mvc.perform(get("/api/state")).andExpect(status().isOk())
                .andExpect(jsonPath("$.tokensHeld.1").value(0)).andExpect(jsonPath("$.phase").value("IDLE"));
    }

    @Test
    void uneDemandeRecueFaitCederLeJeton() throws Exception {
        String body = """
                {"msgId":"R3-1-1","from":3,"ts":5,"seq":1,"forks":[1,3],"needed":1,"lamport":5,"vector":{"P3":1}}""";
        mvc.perform(post("/protocol/request").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(3)).untilAsserted(() ->
                mvc.perform(get("/api/state")).andExpect(jsonPath("$.tokensInTransit.1").exists()));
    }

    @Test
    void lInjectionDePerteRepondTroisCentsQuatreVingtsTreize() throws Exception {
        mvc.perform(post("/admin/drop-rate?p=1.0")).andExpect(status().isOk()).andExpect(jsonPath("$.faults.dropRate").value(1.0));
        String body = """
                {"msgId":"L2-1","from":2,"ts":1,"lamport":2,"vector":{}}""";
        mvc.perform(post("/protocol/release").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isServiceUnavailable());
        mvc.perform(post("/admin/drop-rate?p=0")).andExpect(status().isOk());
        mvc.perform(post("/protocol/release").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
    }

    @Test
    void pauseEtReprise() throws Exception {
        mvc.perform(post("/admin/pause")).andExpect(jsonPath("$.paused").value(true));
        mvc.perform(post("/admin/resume")).andExpect(jsonPath("$.paused").value(false));
    }
}
