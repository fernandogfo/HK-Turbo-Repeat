package org.example;

import org.example.hk.HotkeyApplication;
import org.example.hk.HotkeyEngine;
import org.example.hk.config.ConfigLoader;
import org.example.hk.ui.MainFrame;
import org.example.hk.util.Log;
import org.example.hk.win32.AdminElevation;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Ponto de entrada: GUI por padrão, com elevação obrigatória. */
public class Main {
    public static void main(String[] args) {
        List<String> argList = List.of(args);
        boolean headless = argList.stream().anyMatch(a -> a.equalsIgnoreCase("--headless") || a.equalsIgnoreCase("--console"));
        Path configPath = ConfigLoader.DEFAULT_PATH;

        if (!AdminElevation.isProcessElevated()) {
            boolean relaunched = AdminElevation.relaunchElevated(new ArrayList<>(argList));
            if (!relaunched) {
                String message = "HK Turbo-Repeat precisa ser executado como administrador para funcionar em jogos.";
                if (headless) {
                    System.err.println(message);
                } else {
                    JOptionPane.showMessageDialog(null, message, "Permissão de administrador necessária", JOptionPane.ERROR_MESSAGE);
                }
                System.exit(1);
            }
            return;
        }

        if (headless) {
            HotkeyApplication.run(configPath);
            return;
        }

        HotkeyEngine engine = HotkeyEngine.create(configPath);
        Runtime.getRuntime().addShutdownHook(new Thread(engine::shutdown, "hk-shutdown"));
        try {
            engine.start();
            MainFrame.launch(engine);
        } catch (Throwable throwable) {
            Log.error("Falha ao iniciar HK Turbo-Repeat", throwable);
            JOptionPane.showMessageDialog(null, "Falha ao iniciar: " + throwable.getMessage(), "Erro", JOptionPane.ERROR_MESSAGE);
            engine.shutdown();
            System.exit(1);
        }
    }
}
