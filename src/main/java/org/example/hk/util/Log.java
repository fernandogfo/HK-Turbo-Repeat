package org.example.hk.util;

import java.time.LocalTime;

/** Registro simples de eventos relevantes. Avisos e erros sempre aparecem. */
public final class Log {
    private static volatile boolean enabled = false;

    private Log() {
    }

    public static void setEnabled(boolean value) {
        enabled = value;
    }

    public static void info(String message) {
        if (enabled) {
            out("INFO", message);
        }
    }

    /** Mensagem de estado crítica: aparece mesmo com log desligado. */
    public static void always(String message) {
        out("STATE", message);
    }

    public static void warn(String message) {
        out("WARN", message);
    }

    public static void error(String message, Throwable throwable) {
        String detail = throwable == null ? "" : " :: " + throwable;
        out("ERROR", message + detail);
    }

    private static void out(String level, String message) {
        System.out.printf("[%s] %s - %s%n", LocalTime.now().withNano(0), level, message);
    }
}
