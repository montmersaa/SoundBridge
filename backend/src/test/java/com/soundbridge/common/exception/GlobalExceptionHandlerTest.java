package com.soundbridge.common.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    @RestController
    static class Throwing {
        @GetMapping("/conflict")
        void conflict() {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Track is already RESOLVED");
        }

        @GetMapping("/upstream")
        void upstream() {
            throw HttpClientErrorException.create(HttpStatus.FORBIDDEN, "Forbidden", HttpHeaders.EMPTY,
                    "{\"secret\":\"internal detail\"}".getBytes(), null);
        }

        @GetMapping("/boom")
        void boom() {
            throw new NullPointerException("db password is hunter2");
        }

        @GetMapping("/jobs/{id}")
        String job(@PathVariable UUID id) {
            return id.toString();
        }
    }

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new Throwing()).setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void responseStatusExceptionKeepsItsStatusAndReason() throws Exception {
        mvc.perform(get("/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Track is already RESOLVED"))
                .andExpect(jsonPath("$.path").value("/conflict"));
    }

    @Test
    void providerErrorBecomesBadGatewayWithoutItsBody() throws Exception {
        mvc.perform(get("/upstream"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("The music service returned an error (403)."))
                .andExpect(content().string(not(containsString("internal detail"))));
    }

    @Test
    void unexpectedErrorIsGeneric() throws Exception {
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("hunter2"))));
    }

    @Test
    void malformedUuidIsBadRequest() throws Exception {
        mvc.perform(get("/jobs/not-a-uuid")).andExpect(status().isBadRequest());
    }
}
