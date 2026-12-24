package com.soundbridge.auth;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class OAuthReturnControllerTest {

    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new OAuthReturnController("http://127.0.0.1:5173")).build();

    @Test
    void successGoesBackToTheAppWithProvider() throws Exception {
        mvc.perform(get("/login/oauth2/code/spotify"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://127.0.0.1:5173/?linked=spotify"));
    }

    @Test
    void declinedLoginCarriesTheError() throws Exception {
        mvc.perform(get("/login/oauth2/code/google").param("error", "access_denied"))
                .andExpect(header().string("Location", "http://127.0.0.1:5173/?link_error=access_denied&provider=google"));
    }
}
