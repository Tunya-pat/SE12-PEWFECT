package com.example.project.admin.support.service;

import java.io.IOException;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Component
public class TicketUpdates {
    private record Listener(String ownerId, boolean staff, SseEmitter emitter) {}

    private final Set<Listener> listeners = ConcurrentHashMap.newKeySet();

    public SseEmitter subscribe(String ownerId, boolean staff) {
        var emitter = new SseEmitter(60_000L);
        var listener = new Listener(ownerId, staff, emitter);
        Runnable remove = () -> listeners.remove(listener);
        emitter.onCompletion(remove);
        emitter.onTimeout(remove);
        emitter.onError(error -> remove.run());
        listeners.add(listener);
        send(listener, "ready");
        return emitter;
    }

    public void changed(String ownerId, boolean internal) {
        for (Listener listener : listeners) {
            if (listener.staff() || (!internal && Objects.equals(ownerId, listener.ownerId()))) {
                send(listener, "changed");
            }
        }
    }

    private void send(Listener listener, String event) {
        try {
            // Signal only. The browser reloads through the existing authenticated APIs.
            listener.emitter().send(SseEmitter.event().name(event).data("1"));
        } catch (IOException | IllegalStateException e) {
            listeners.remove(listener);
            listener.emitter().complete();
        }
    }
}
