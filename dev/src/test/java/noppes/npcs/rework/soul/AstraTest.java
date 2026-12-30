package noppes.npcs.rework.soul;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.Test;
import static org.junit.Assert.*;

public class AstraTest {
    @Test public void actualQuotaFailuresOnly() {
        for (String message : new String[]{"rate_limit", "rate_limit_error", "usage_limit_reached",
                "You've hit your limit · resets 6pm", "Too many requests", "API Error: 429",
                "{\"status\":429}", "quota exceeded", "insufficient_quota", "Credit balance is too low"}) {
            assertTrue(message, Astra.limited(message));
        }
        for (String other : new String[]{"invalid API key", "no conversation found", "network timeout",
                "max_tokens", "context length exceeded", "prompt is too long", "HTTP 529 overloaded",
                "normal answer with 429 blocks", "rate_limit_event", "permission denied"}) {
            assertFalse(other, Astra.limited(other));
        }
    }

    @Test public void warningDoesNotSwitch() {
        JsonObject event = new JsonParser().parse("{\"type\":\"rate_limit_event\",\"rate_limit_info\":{\"status\":\"allowed_warning\"}}").getAsJsonObject();
        assertFalse(Astra.rejected(event));
        event.getAsJsonObject("rate_limit_info").addProperty("status", "rejected");
        assertTrue(Astra.rejected(event));
    }

    @Test public void returnsToClaudeAfterResetOrProbeDelay() {
        long now = 1800000000000L;
        assertEquals(now + 65000, Astra.retryAt(now, now / 1000 + 60));
        assertEquals(now + 65000, Astra.retryAt(now, now + 60000));
        assertEquals(now + 900000, Astra.retryAt(now, 0));
        assertEquals(now + 900000, Astra.retryAt(now, now - 1));
    }

    @Test public void neverReplayATurnWithEffects() {
        assertTrue(Session.replay(false, false));
        assertFalse(Session.replay(true, false));
        assertFalse(Session.replay(false, true));
        assertFalse(Session.replay(true, true));
    }
}
