package com.groundtruth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class GroundTruthApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthEndpointRespondsOk() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.application").value("GroundTruth AI"))
                .andExpect(jsonPath("$.defaultCity").value("Hyderabad"));
    }

    @Test
    void metaConfigEndpointRespondsOk() throws Exception {
        mockMvc.perform(get("/api/v1/meta/config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.defaultCity.cityId").value("hyd-in"));
    }
}
