package org.example.hk.win32;

import com.sun.jna.Native;
import com.sun.jna.win32.StdCallLibrary;
import org.example.hk.util.Log;

/** Ajusta a resolução do timer do Windows para permitir intervalos de poucos milissegundos. */
public final class NativeTimer {
    private static final Winmm WINMM = Native.load("winmm", Winmm.class);
    private static boolean active = false;

    private NativeTimer() {
    }

    public static synchronized void begin(int period) {
        if (active) {
            return;
        }
        int result = WINMM.timeBeginPeriod(period);
        if (result != 0) {
            Log.warn("timeBeginPeriod(" + period + ") retornou " + result + ". A taxa pode ficar imprecisa.");
        } else {
            active = true;
            Log.info("Resolução do timer ajustada para " + period + " ms.");
        }
    }

    public static synchronized void end(int period) {
        if (!active) {
            return;
        }
        WINMM.timeEndPeriod(period);
        active = false;
        Log.info("Resolução do timer restaurada.");
    }

    private interface Winmm extends StdCallLibrary {
        int timeBeginPeriod(int uPeriod);

        int timeEndPeriod(int uPeriod);
    }
}
