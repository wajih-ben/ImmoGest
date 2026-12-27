package com.immogest.web.support;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Request-local timings only; never caches identities or logs SQL parameters/tokens. */
public final class RequestPerformance {
    private static final Logger LOG = Logger.getLogger(RequestPerformance.class.getName());
    private static final ThreadLocal<Map<String, Long>> TIMES = new ThreadLocal<>();
    private RequestPerformance() {}
    public static void start() { TIMES.set(new LinkedHashMap<>()); }
    public static <T> T measure(String phase, Supplier<T> work) {
        long start = System.nanoTime();
        try { return work.get(); } finally { record(phase, start); }
    }
    public static void record(String phase, long start) {
        Map<String, Long> times = TIMES.get();
        if (times != null) times.merge(phase, System.nanoTime() - start, Long::sum);
    }
    public static void publish(HttpServletResponse response) {
        Map<String, Long> times = TIMES.get();
        if (times == null || response.isCommitted()) return;
        StringJoiner value = new StringJoiner(", ");
        times.forEach((phase, nanos) -> value.add(phase + ";dur=" + String.format(Locale.ROOT, "%.2f", nanos / 1_000_000.0)));
        if (value.length() > 0) response.setHeader("Server-Timing", value.toString());
    }
    public static void render(HttpServletRequest request, HttpServletResponse response, String view)
            throws ServletException, IOException {
        publish(response);
        long start = System.nanoTime();
        try { request.getRequestDispatcher(view).forward(request, response); }
        finally { record("render", start); }
    }
    public static void finish(String path) {
        Map<String, Long> times = TIMES.get();
        try {
            if (times != null && !times.isEmpty()) {
                StringJoiner values = new StringJoiner(" ");
                times.forEach((phase, nanos) -> values.add(phase + "Ms=" + String.format(Locale.ROOT, "%.2f", nanos / 1_000_000.0)));
                LOG.info("request_phases path=" + path + " " + values);
            }
        } finally { TIMES.remove(); }
    }
}
