package com.c360;

import static org.assertj.core.api.Assertions.assertThat;

import com.c360.security.ApiAccessException;
import com.c360.security.Caller;
import com.c360.security.CallerVerifier;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** The whole app over HTTP, with Zoho's "who is this token?" answer stubbed. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiTest {
    @LocalServerPort int port;

    @TestConfiguration
    static class StubZoho {
        @Bean @Primary
        CallerVerifier stubVerifier() {
            return token -> switch (token) {
                case "admin-of-org1" -> new Caller("org1", "u1", true, token);
                case "user-of-org1" -> new Caller("org1", "u2", false, token);
                default -> throw ApiAccessException.unauthorized("Your Zoho sign-in could not be verified.");
            };
        }
    }

    private HttpResponse<String> call(String method, String path, String token) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
        if (token != null) b.header("Authorization", "Zoho-oauthtoken " + token);
        return HttpClient.newHttpClient().send(b.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void noTokenMeansNoData() throws Exception {
        assertThat(call("GET", "/api/v1/tenants/org1/customers/123/360", null).statusCode()).isEqualTo(401);
        assertThat(call("POST", "/api/v1/tenants/org1/setup/scan", null).statusCode()).isEqualTo(401);
    }

    @Test
    void forgedTokenIsRejected() throws Exception {
        assertThat(call("GET", "/api/v1/tenants/org1/ui-config", "made-up").statusCode()).isEqualTo(401);
    }

    @Test
    void callerCannotReachAnotherOrg() throws Exception {
        assertThat(call("GET", "/api/v1/tenants/evil/ui-config", "user-of-org1").statusCode()).isEqualTo(403);
        assertThat(call("POST", "/api/v1/tenants/evil/setup/approve", "admin-of-org1").statusCode()).isEqualTo(403);
    }

    @Test
    void onlyAdminsCanRunSetup() throws Exception {
        assertThat(call("POST", "/api/v1/tenants/org1/setup/scan", "user-of-org1").statusCode()).isEqualTo(403);
        assertThat(call("POST", "/api/v1/tenants/org1/setup/approve", "user-of-org1").statusCode()).isEqualTo(403);
        assertThat(call("POST", "/api/v1/tenants/org1/setup/approve", "admin-of-org1").statusCode()).isEqualTo(409);
    }

    @Test
    void verifiedUserOfUnconfiguredOrgGetsSetupRequired() throws Exception {
        var r = call("GET", "/api/v1/tenants/org1/ui-config", "user-of-org1");
        assertThat(r.statusCode()).isEqualTo(409);
        assertThat(r.body()).contains("not set up");
    }

    @Test
    void recordIdMustBeNumeric() throws Exception {
        assertThat(call("GET", "/api/v1/tenants/org1/customers/..%2Fsettings/360", "user-of-org1").statusCode()).isIn(400, 404);
    }

    @Test
    void healthIsUpWithoutToken() throws Exception {
        assertThat(call("GET", "/actuator/health", null).statusCode()).isEqualTo(200);
    }
}
