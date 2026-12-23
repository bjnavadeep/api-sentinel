package com.apisentinel;

import com.apisentinel.model.*;
import com.apisentinel.config.WorkspaceUser;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import com.apisentinel.repository.*;
import com.apisentinel.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"sentinel.seed-demo=false", "sentinel.initial-delay-ms=3600000","sentinel.legacy-owner-email=legacy@example.com"})
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class MonitoringIntegrationTest {
    @Autowired MonitorRepository monitors;
    @Autowired AccountRepository accounts;
    @Autowired AccountService accountService;
    private WorkspaceUser current;
    @Autowired CheckRepository checks;
    @Autowired IncidentRepository incidents;
    @Autowired CheckRecorder recorder;
    @Autowired MonitorService service;
    @Autowired MonitoringEngine engine;
    @Autowired MockMvc mvc;

    @BeforeEach void reset() throws Exception {
        waitForCycle();
        incidents.deleteAll(); checks.deleteAll(); monitors.deleteAll(); accounts.deleteAll();
        var account=accountService.register("Test User","test@example.com","test-password-123");
        current=new WorkspaceUser(account.id,account.name,account.email,account.passwordHash);
    }

    private void waitForCycle() throws Exception {
        long deadline = System.nanoTime() + 10_000_000_000L;
        while (engine.isRunning() && System.nanoTime() < deadline) Thread.sleep(25);
        assertFalse(engine.isRunning(), "Monitoring cycle should finish");
    }

    @Test void outageOpensOneIncidentThenRecoveryClosesIt() throws Exception {
        var m = service.add(current.id(), "Payment", "demo:flaky");
        assertTrue(engine.trigger());
        waitForCycle();
        assertEquals(Status.UP, monitors.findById(m.id).orElseThrow().status);
        assertTrue(engine.trigger());
        waitForCycle();
        assertEquals(Status.DOWN, monitors.findById(m.id).orElseThrow().status);
        assertEquals(1, incidents.countByResolvedAtIsNull());
        assertTrue(engine.trigger());
        waitForCycle();
        assertEquals(1, incidents.count(), "Repeated failures share an incident");
        assertTrue(engine.trigger());
        waitForCycle();
        assertEquals(Status.UP, monitors.findById(m.id).orElseThrow().status);
        assertEquals(0, incidents.countByResolvedAtIsNull());
        assertEquals(4, checks.count());
        mvc.perform(get("/api/dashboard").with(user(current)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.uptime").value(50.0))
            .andExpect(jsonPath("$.openIncidents").value(0))
            .andExpect(jsonPath("$.monitors[0].totalChecks").value(4));
        mvc.perform(get("/api/monitors/{id}/history",m.id).with(user(current)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4));
    }

    @Test void validatesTargetsAndPausePreventsNewChecks() throws Exception {
        mvc.perform(post("/api/monitors").with(user(current)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Bad\",\"target\":\"http://localhost:8080/\"}"))
            .andExpect(status().isBadRequest());
        mvc.perform(post("/api/monitors").with(user(current)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"name\":\"Healthy\",\"target\":\"demo:healthy\"}"))
            .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"));
        Long id = monitors.findAll().get(0).id;
        mvc.perform(patch("/api/monitors/{id}/active",id).with(user(current)).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content("{\"active\":false}")).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        assertTrue(engine.trigger());
        waitForCycle();
        assertEquals(0, checks.count());
    }

    @Test void overlappingCyclesAreRejected() throws Exception {
        service.add(current.id(), "Flaky retry", "demo:retry");
        assertTrue(engine.trigger());
        assertFalse(engine.trigger());
        waitForCycle();
        assertEquals(1, checks.count());
        assertEquals(2, checks.findAll().get(0).attempts);
    }

    @Test void securityAndWorkspaceOwnership() throws Exception {
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/checks/run").with(user(current))).andExpect(status().isForbidden());
        var monitor=service.add(current.id(),"Private","demo:healthy");
        var account=accountService.register("Second","second@example.com","another-password-123");
        var other=new WorkspaceUser(account.id,account.name,account.email,account.passwordHash);
        mvc.perform(get("/api/dashboard").with(user(other)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/api/monitors/{id}/history", monitor.id).with(user(other)))
            .andExpect(status().isNotFound());
        mvc.perform(patch("/api/monitors/{id}/active", monitor.id).with(user(other)).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
            .andExpect(status().isNotFound());
        assertTrue(monitors.findById(monitor.id).orElseThrow().active);
        assertFalse(accounts.findByEmail("test@example.com").orElseThrow().passwordHash.equals("test-password-123"));
    }

    @Test void legacyDataCanOnlyBeClaimedByDesignatedAccount() throws Exception {
        var legacy=monitors.save(new Monitor("Previous monitor","demo:healthy"));
        recorder.record(legacy.id, new RetryPolicy.Outcome(Status.UP,200,100L,1,"Legacy result"));
        mvc.perform(get("/api/dashboard").with(user(current)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(0));
        var imported=accountService.register("Legacy owner","legacy@example.com","legacy-password-123");
        var owner=new WorkspaceUser(imported.id,imported.name,imported.email,imported.passwordHash);
        mvc.perform(get("/api/dashboard").with(user(owner)))
            .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(1))
            .andExpect(jsonPath("$.totalChecks").value(1));
        assertEquals(imported.id,monitors.findById(legacy.id).orElseThrow().ownerId);
    }
}
