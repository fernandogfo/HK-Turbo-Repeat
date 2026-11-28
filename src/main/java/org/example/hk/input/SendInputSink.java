package org.example.hk.input;

import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import org.example.hk.util.Log;

/** Implementação de InputSink usando SendInput com scan codes. */
public final class SendInputSink implements InputSink {
    private final User32 user32 = User32.INSTANCE;

    @Override
    public void sendDown(int scanCode, boolean extended) {
        send(scanCode, extended, false);
    }

    @Override
    public void sendUp(int scanCode, boolean extended) {
        send(scanCode, extended, true);
    }

    @Override
    public void close() {
        // Nada a liberar: SendInput não mantém recursos nativos próprios.
    }

    private void send(int scanCode, boolean extended, boolean keyUp) {
        WinUser.INPUT input = new WinUser.INPUT();
        input.type = new WinDef.DWORD(WinUser.INPUT.INPUT_KEYBOARD);

        WinUser.KEYBDINPUT keyboard = new WinUser.KEYBDINPUT();
        keyboard.wVk = new WinDef.WORD(0);
        keyboard.wScan = new WinDef.WORD(scanCode);
        int flags = WinUser.KEYBDINPUT.KEYEVENTF_SCANCODE;
        if (extended) {
            flags |= WinUser.KEYBDINPUT.KEYEVENTF_EXTENDEDKEY;
        }
        if (keyUp) {
            flags |= WinUser.KEYBDINPUT.KEYEVENTF_KEYUP;
        }
        keyboard.dwFlags = new WinDef.DWORD(flags);
        keyboard.time = new WinDef.DWORD(0);
        keyboard.dwExtraInfo = null;

        WinUser.INPUT.INPUT_UNION union = new WinUser.INPUT.INPUT_UNION();
        union.ki = keyboard;
        union.setType("ki");
        input.input = union;

        WinDef.DWORD sent = user32.SendInput(
                new WinDef.DWORD(1),
                new WinUser.INPUT[]{input},
                input.size()
        );
        if (sent.intValue() != 1) {
            Log.warn("SendInput enviou " + sent.intValue() + " de 1 evento(s).");
        }
    }
}
