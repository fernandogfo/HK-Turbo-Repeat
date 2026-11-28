package org.example.hk.win32;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import org.example.hk.model.KeyEvent;
import org.example.hk.util.Log;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Hook global de teclado (WH_KEYBOARD_LL) com message pump própria. */
public final class Win32KeyboardHook {
    private static final int HC_ACTION = 0;
    private static final int LLKHF_EXTENDED = 0x01;
    private static final int LLKHF_INJECTED = 0x10;
    private static final int WM_KEYDOWN = 0x0100;
    private static final int WM_KEYUP = 0x0101;
    private static final int WM_SYSKEYDOWN = 0x0104;
    private static final int WM_SYSKEYUP = 0x0105;
    private static final int WM_APP_STOP = 0x8001;

    private final User32 user32 = User32.INSTANCE;
    private final BlockingQueue<KeyEvent> queue = new LinkedBlockingQueue<>();
    private final WinUser.LowLevelKeyboardProc callback = this::onKeyboardEvent;

    private volatile WinUser.HHOOK hook;
    private volatile int hookThreadId;
    private volatile Thread thread;
    private volatile boolean running = false;

    public void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this::pump, "hk-hook");
        thread.setDaemon(true);
        thread.start();
        try {
            waitUntilInstalled();
        } catch (RuntimeException exception) {
            stop();
            throw exception;
        }
    }

    /** Retorna um evento ou null se o timeout expirar. */
    public KeyEvent takeEvent() throws InterruptedException {
        return queue.poll(200, TimeUnit.MILLISECONDS);
    }

    public void stop() {
        if (!running) {
            return;
        }
        running = false;
        int threadId = hookThreadId;
        if (threadId != 0) {
            user32.PostThreadMessage(
                    threadId,
                    WM_APP_STOP,
                    new WinDef.WPARAM(0),
                    new WinDef.LPARAM(0)
            );
        }
        if (thread != null) {
            try {
                thread.join(3000);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void waitUntilInstalled() {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (hook == null && running && System.nanoTime() < deadline) {
            try {
                Thread.sleep(1);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        if (hook == null) {
            throw new IllegalStateException("Não foi possível instalar o hook de teclado.");
        }
    }

    private void pump() {
        hookThreadId = Kernel32.INSTANCE.GetCurrentThreadId();
        WinDef.HMODULE module = Kernel32.INSTANCE.GetModuleHandle(null);
        WinDef.HINSTANCE instance = new WinDef.HINSTANCE();
        if (module != null) {
            instance.setPointer(module.getPointer());
        }
        hook = user32.SetWindowsHookEx(WinUser.WH_KEYBOARD_LL, callback, instance, 0);
        if (hook == null) {
            Log.error("SetWindowsHookEx falhou. Código: " + com.sun.jna.Native.getLastError(), null);
            running = false;
            return;
        }
        Log.info("Hook de teclado instalado.");

        WinUser.MSG message = new WinUser.MSG();
        while (running) {
            int result = user32.GetMessage(message, null, 0, 0);
            if (result <= 0 || message.message == WM_APP_STOP) {
                break;
            }
            user32.TranslateMessage(message);
            user32.DispatchMessage(message);
        }

        user32.UnhookWindowsHookEx(hook);
        hook = null;
        Log.info("Hook de teclado removido.");
    }

    private WinDef.LRESULT onKeyboardEvent(int nCode, WinDef.WPARAM wParam, WinUser.KBDLLHOOKSTRUCT data) {
        try {
            if (nCode >= HC_ACTION && data != null) {
                long message = wParam.longValue() & 0xFFFFFFFFL;
                boolean pressed = message == WM_KEYDOWN || message == WM_SYSKEYDOWN;
                boolean released = message == WM_KEYUP || message == WM_SYSKEYUP;
                if (pressed || released) {
                    int vk = KeyCodes.normalize(data.vkCode);
                    int scanCode = data.scanCode & 0xFFFF;
                    boolean extended = (data.flags & LLKHF_EXTENDED) != 0 || KeyCodes.isExtended(vk);
                    boolean injected = (data.flags & LLKHF_INJECTED) != 0;
                    queue.offer(new KeyEvent(
                            vk,
                            scanCode,
                            pressed,
                            extended,
                            injected,
                            System.nanoTime()
                    ));
                }
            }
        } catch (Throwable throwable) {
            Log.error("Erro no callback do hook de teclado", throwable);
        }
        return callNext(nCode, wParam, data);
    }

    private WinDef.LRESULT callNext(int nCode, WinDef.WPARAM wParam, WinUser.KBDLLHOOKSTRUCT data) {
        WinUser.HHOOK current = hook;
        if (current == null) {
            return new WinDef.LRESULT(0);
        }
        Pointer pointer = data == null ? null : data.getPointer();
        WinDef.LPARAM lParam = pointer == null
                ? new WinDef.LPARAM(0)
                : new WinDef.LPARAM(Pointer.nativeValue(pointer));
        return user32.CallNextHookEx(current, nCode, wParam, lParam);
    }
}
