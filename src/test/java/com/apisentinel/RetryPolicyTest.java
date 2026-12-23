package com.apisentinel;

import com.apisentinel.model.*;
import com.apisentinel.service.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RetryPolicyTest {
    private final ProbeClient probe = mock(ProbeClient.class);
    private final RetryPolicy retry = new RetryPolicy(probe, 3, 1000);
    private final Monitor monitor = new Monitor("Test service", "demo:healthy");

    @Test void healthyResponseIsUp() throws Exception {
        when(probe.probe(monitor, 1)).thenReturn(new ProbeClient.Attempt(200, 110L, "OK"));
        var outcome = retry.check(monitor);
        assertEquals(Status.UP, outcome.status());
        assertEquals(1, outcome.attempts());
    }

    @Test void slowResponseIsNotDowntime() throws Exception {
        when(probe.probe(monitor, 1)).thenReturn(new ProbeClient.Attempt(200, 1000L, "OK"));
        assertEquals(Status.SLOW, retry.check(monitor).status());
    }

    @Test void transientFailureIsRetried() throws Exception {
        when(probe.probe(monitor, 1)).thenReturn(new ProbeClient.Attempt(null, null, "Timeout"));
        when(probe.probe(monitor, 2)).thenReturn(new ProbeClient.Attempt(200, 120L, "OK"));
        var result = retry.check(monitor);
        assertEquals(Status.UP, result.status());
        assertEquals(2, result.attempts());
    }

    @Test void permanentClientErrorIsNotRetried() throws Exception {
        when(probe.probe(monitor, 1)).thenReturn(new ProbeClient.Attempt(404, 50L, "Missing"));
        var result = retry.check(monitor);
        assertEquals(Status.DOWN, result.status());
        assertEquals(1, result.attempts());
        verifyNoMoreInteractionsAfterFirst();
    }

    private void verifyNoMoreInteractionsAfterFirst() throws Exception {
        verify(probe).probe(monitor,1);
        verifyNoMoreInteractions(probe);
    }

    @Test void threeServerFailuresDeclareDown() throws Exception {
        for(int i=1;i<=3;i++)
            when(probe.probe(monitor, i)).thenReturn(new ProbeClient.Attempt(503, 60L, "Unavailable"));
        var result = retry.check(monitor);
        assertEquals(Status.DOWN, result.status());
        assertEquals(3, result.attempts());
    }
}
