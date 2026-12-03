package vn.rikkei.jobmatch;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import vn.rikkei.jobmatch.ai.LlmClient;
import vn.rikkei.jobmatch.common.BusinessException;
import java.net.ServerSocket;
import java.time.Duration;
import static org.junit.jupiter.api.Assertions.*;

class LlmClientTest {
    @Test void missingApiKeyReturnsSafe503() {
        LlmClient client = new LlmClient(new ObjectMapper(), "http://127.0.0.1:1", "", "fake", 1);
        BusinessException ex = assertThrows(BusinessException.class, () -> client.complete("system", "user"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatus());
        assertEquals("AI_UNAVAILABLE", ex.getCode());
    }

    @Test void connectionFailureReturnsSafe503Promptly() throws Exception {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) { port = socket.getLocalPort(); }
        LlmClient client = new LlmClient(new ObjectMapper(), "http://127.0.0.1:" + port, "test-key", "fake", 1);
        assertTimeout(Duration.ofSeconds(4), () -> {
            BusinessException ex = assertThrows(BusinessException.class, () -> client.complete("system", "user"));
            assertEquals("AI_UNAVAILABLE", ex.getCode());
            assertFalse(ex.getMessage().contains("test-key"));
        });
    }
}
