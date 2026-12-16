package com.example.invoicing.controller;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class SpaControllerTest {

    private final MockMvc mockMvc = standaloneSetup(new SpaController()).build();

    @Test
    void forwardsRootToFrontend() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void forwardsSpendingRouteToFrontend() throws Exception {
        mockMvc.perform(get("/spending"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }
}
