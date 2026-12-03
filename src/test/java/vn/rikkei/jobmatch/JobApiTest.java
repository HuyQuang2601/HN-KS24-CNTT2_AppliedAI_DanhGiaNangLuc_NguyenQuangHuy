package vn.rikkei.jobmatch;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class JobApiTest {
    @Autowired MockMvc mvc;

    @Test void skillSearchIsCaseInsensitiveSubstring() throws Exception {
        mvc.perform(get("/api/jobs?skill=jAvA")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/jobs?skill=sql")).andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test void searchOnlyReturnsOpenJobs() throws Exception {
        mvc.perform(get("/api/jobs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[*].status", everyItem(is("OPEN"))))
                .andExpect(jsonPath("$.content[0].id").value(3));
    }

    @Test void cannotApplyToClosedJob() throws Exception {
        mvc.perform(post("/api/jobs/4/applications").contentType("application/json")
                .content("{\"candidateEmail\":\"new@example.com\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("JOB_CLOSED"));
    }

    @Test void hiringClosesJobAndPreventsFurtherApplications() throws Exception {
        change(1, "REVIEWING", 200, null);
        change(1, "HIRED", 200, null);
        mvc.perform(get("/api/jobs/1")).andExpect(jsonPath("$.status").value("CLOSED"));
        mvc.perform(post("/api/jobs/1/applications").contentType("application/json")
                .content("{\"candidateEmail\":\"another@example.com\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("JOB_CLOSED"));
        mvc.perform(get("/api/jobs/stats")).andExpect(jsonPath("$.byLevel[0].openJobs").value(0))
                .andExpect(jsonPath("$.byLevel[0].applications").value(1));
    }

    @Test void rejectsInvalidTransitionsAndUnknownApplications() throws Exception {
        change(1, "HIRED", 409, "INVALID_TRANSITION");
        change(1, "SUBMITTED", 409, "INVALID_TRANSITION");
        change(1, "REJECTED", 200, null);
        change(1, "REVIEWING", 409, "INVALID_TRANSITION");
        change(9999, "REVIEWING", 404, "NOT_FOUND");
        change(2, "REJECTED", 200, null);
    }

    @Test void validatesStatusBodyAndMalformedRequests() throws Exception {
        for (String value : new String[]{"UNKNOWN", "", "reviewing"}) change(1, value, 400, "VALIDATION_FAILED");
        mvc.perform(patch("/api/applications/1/status").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("status"));
        mvc.perform(patch("/api/applications/1/status").contentType("application/json").content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("BAD_REQUEST"));
        mvc.perform(get("/api/jobs?page=-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/jobs?size=abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/jobs?level=UNKNOWN")).andExpect(status().isBadRequest());
    }

    @Test void listsApplicationsWithStatusAndMissingJobRules() throws Exception {
        mvc.perform(get("/api/jobs/2/applications")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", contains(2, 3)));
        mvc.perform(get("/api/jobs/2/applications?status=SUBMITTED"))
                .andExpect(jsonPath("$[*].id", contains(3)));
        mvc.perform(get("/api/jobs/3/applications")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/jobs/9999/applications")).andExpect(status().isNotFound());
        mvc.perform(get("/api/jobs/2/applications?status=UNKNOWN")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    @Test void statsIncludesEveryLevelInOrderWithoutJoinOvercount() throws Exception {
        mvc.perform(get("/api/jobs/stats")).andExpect(status().isOk()).andExpect(content().json("""
                {"byLevel":[{"level":"INTERN","openJobs":1,"applications":1},
                {"level":"FRESHER","openJobs":2,"applications":2},
                {"level":"JUNIOR","openJobs":1,"applications":0},
                {"level":"MIDDLE","openJobs":0,"applications":0}]}
                """, true));
    }

    @Test void existingApplicationApiPreservesDuplicateAndValidationRules() throws Exception {
        mvc.perform(post("/api/jobs/3/applications").contentType("application/json")
                .content("{\"candidateEmail\":\"New@Example.com\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("SUBMITTED"));
        mvc.perform(post("/api/jobs/3/applications").contentType("application/json")
                .content("{\"candidateEmail\":\"new@example.com\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("ALREADY_APPLIED"));
        mvc.perform(post("/api/jobs/3/applications").contentType("application/json")
                .content("{\"candidateEmail\":\"bad\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }

    private void change(long id, String next, int expectedStatus, String error) throws Exception {
        var result = mvc.perform(patch("/api/applications/" + id + "/status").contentType("application/json")
                .content("{\"status\":\"" + next + "\"}"))
                .andExpect(status().is(expectedStatus));
        if (error != null) result.andExpect(jsonPath("$.error").value(error));
        else result.andExpect(jsonPath("$.status").value(next));
    }
}
