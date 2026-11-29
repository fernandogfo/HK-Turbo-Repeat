package org.example.hk.ui;

import org.example.hk.config.ConfigLoader;
import org.example.hk.win32.KeyCodes;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.concurrent.atomic.AtomicReference;

final class KeyCaptureDialog {
    private KeyCaptureDialog() {
    }

    static String capture(Component parent) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, "Capturar tecla", JDialog.ModalityType.APPLICATION_MODAL);
        JLabel label = new JLabel("Pressione a tecla desejada. Esc para cancelar.", JLabel.CENTER);
        label.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 20, 20, 20));
        dialog.getContentPane().add(label, BorderLayout.CENTER);
        dialog.setSize(360, 120);
        dialog.setLocationRelativeTo(owner);

        AtomicReference<String> captured = new AtomicReference<>();
        KeyEventDispatcher dispatcher = event -> {
            if (event.getID() != KeyEvent.KEY_PRESSED) {
                return false;
            }
            int keyCode = event.getKeyCode();
            if (keyCode == KeyEvent.VK_ESCAPE) {
                dialog.dispose();
                return true;
            }
            String name = nameForAwtKeyCode(keyCode, event.getKeyLocation());
            if (name != null) {
                captured.set(name);
                dialog.dispose();
            }
            return true;
        };

        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(dispatcher);
            }

            @Override
            public void windowClosed(WindowEvent e) {
                KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(dispatcher);
            }
        });

        dialog.setVisible(true);
        return captured.get();
    }

    static String nameForAwtKeyCode(int keyCode, int location) {
        return switch (keyCode) {
            case KeyEvent.VK_CONTROL -> "CTRL";
            case KeyEvent.VK_SHIFT -> "SHIFT";
            case KeyEvent.VK_ALT -> "ALT";
            case KeyEvent.VK_WINDOWS, KeyEvent.VK_META -> "WIN";
            case KeyEvent.VK_SPACE -> "SPACE";
            case KeyEvent.VK_ENTER -> "ENTER";
            case KeyEvent.VK_TAB -> "TAB";
            case KeyEvent.VK_ESCAPE -> "ESC";
            case KeyEvent.VK_INSERT -> "INSERT";
            case KeyEvent.VK_DELETE -> "DELETE";
            case KeyEvent.VK_HOME -> "HOME";
            case KeyEvent.VK_END -> "END";
            case KeyEvent.VK_PAGE_UP -> "PAGEUP";
            case KeyEvent.VK_PAGE_DOWN -> "PAGEDOWN";
            case KeyEvent.VK_UP -> "UP";
            case KeyEvent.VK_DOWN -> "DOWN";
            case KeyEvent.VK_LEFT -> "LEFT";
            case KeyEvent.VK_RIGHT -> "RIGHT";
            case KeyEvent.VK_NUMPAD0 -> "NUM0";
            case KeyEvent.VK_NUMPAD1 -> "NUM1";
            case KeyEvent.VK_NUMPAD2 -> "NUM2";
            case KeyEvent.VK_NUMPAD3 -> "NUM3";
            case KeyEvent.VK_NUMPAD4 -> "NUM4";
            case KeyEvent.VK_NUMPAD5 -> "NUM5";
            case KeyEvent.VK_NUMPAD6 -> "NUM6";
            case KeyEvent.VK_NUMPAD7 -> "NUM7";
            case KeyEvent.VK_NUMPAD8 -> "NUM8";
            case KeyEvent.VK_NUMPAD9 -> "NUM9";
            default -> {
                if (keyCode >= KeyEvent.VK_F1 && keyCode <= KeyEvent.VK_F12) {
                    yield "F" + (keyCode - KeyEvent.VK_F1 + 1);
                }
                if (keyCode >= KeyEvent.VK_A && keyCode <= KeyEvent.VK_Z) {
                    yield String.valueOf((char) keyCode);
                }
                if (keyCode >= KeyEvent.VK_0 && keyCode <= KeyEvent.VK_9) {
                    yield String.valueOf((char) keyCode);
                }
                KeyStroke stroke = KeyStroke.getKeyStroke(keyCode, 0);
                if (stroke == null) {
                    yield null;
                }
                String text = KeyEvent.getKeyText(keyCode);
                if (text == null || text.isBlank() || text.startsWith("Unknown")) {
                    yield null;
                }
                yield ConfigLoader.normalizeKeyName(text);
            }
        };
    }
}
