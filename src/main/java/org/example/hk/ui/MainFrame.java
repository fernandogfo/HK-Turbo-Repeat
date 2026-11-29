package org.example.hk.ui;

import org.example.hk.HotkeyEngine;
import org.example.hk.config.Config;
import org.example.hk.config.ConfigLoader;
import org.example.hk.util.Log;
import org.example.hk.win32.KeyCodes;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainFrame extends JFrame implements HotkeyEngine.Listener {
    private final HotkeyEngine engine;
    private final AtomicBoolean applying = new AtomicBoolean(false);

    private final JLabel statusLabel = new JLabel("DISARMED");
    private final JLabel toggleLabel = new JLabel();
    private final JLabel pathLabel = new JLabel();
    private final JLabel messageLabel = new JLabel(" ");

    private final JTextField toggleKeyField = new JTextField(8);
    private final KeyListPanel repeatPanel;
    private final KeyListPanel excludedPanel;
    private final KeyListPanel comboPanel;

    private final JSpinner intervalSpinner = new JSpinner(new SpinnerNumberModel(5, 1, 1000, 1));
    private final JSpinner holdSpinner = new JSpinner(new SpinnerNumberModel(2, 1, 999, 1));
    private final JSpinner maxSpinner = new JSpinner(new SpinnerNumberModel(4, 1, 32, 1));
    private final JCheckBox soundCheck = new JCheckBox("Som ao ativar/desativar");
    private final JCheckBox logCheck = new JCheckBox("Log no console");

    private final JButton armButton = new JButton("Ligar / Desligar");

    public MainFrame(HotkeyEngine engine) {
        super("HK Turbo-Repeat");
        this.engine = engine;
        this.repeatPanel = new KeyListPanel("Teclas permitidas a repetir (vazio = todas não excluídas)", this::markDirty);
        this.excludedPanel = new KeyListPanel("Teclas não repetidas (blacklist)", this::markDirty);
        this.comboPanel = new KeyListPanel("Teclas excluídas que podem repetir com modificador", this::markDirty);

        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));
        add(buildStatusPanel(), BorderLayout.NORTH);
        add(new JScrollPane(buildForm()), BorderLayout.CENTER);
        add(buildActions(), BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(null);

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                engine.removeListener(MainFrame.this);
                engine.shutdown();
            }
        });

        engine.addListener(this);
        loadFromConfig(engine.getConfig());
        refreshState(engine.isArmed(), engine.getConfig());
    }

    private JPanel buildStatusPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 2, 2, 2);
        c.anchor = GridBagConstraints.WEST;

        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD, 20f));
        c.gridx = 0; c.gridy = 0; panel.add(statusLabel, c);
        c.gridx = 1; panel.add(armButton, c);
        c.gridx = 0; c.gridy = 1; c.gridwidth = 2;
        panel.add(toggleLabel, c);
        c.gridy = 2;
        pathLabel.setText("Config: " + engine.getConfigPath().toAbsolutePath().normalize());
        panel.add(pathLabel, c);
        c.gridy = 3;
        messageLabel.setForeground(new Color(80, 80, 80));
        panel.add(messageLabel, c);

        armButton.addActionListener(e -> engine.toggleArmed());
        return panel;
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        int row = 0;
        c.gridx = 0; c.gridy = row; c.gridwidth = 2;
        form.add(buildBasicPanel(), c);
        row++;
        c.gridy = row;
        form.add(repeatPanel, c);
        row++;
        c.gridy = row;
        form.add(excludedPanel, c);
        row++;
        c.gridy = row;
        form.add(comboPanel, c);
        return form;
    }

    private JPanel buildBasicPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Configuração"));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 3, 3, 3);
        c.anchor = GridBagConstraints.WEST;

        JButton captureToggle = new JButton("Capturar toggle");
        captureToggle.addActionListener(e -> captureToggleKey());

        c.gridx = 0; c.gridy = 0; panel.add(new JLabel("Tecla ligar/desligar:"), c);
        c.gridx = 1; panel.add(toggleKeyField, c);
        c.gridx = 2; panel.add(captureToggle, c);

        c.gridx = 0; c.gridy = 1; panel.add(new JLabel("Intervalo entre ciclos (ms):"), c);
        c.gridx = 1; panel.add(intervalSpinner, c);
        c.gridx = 0; c.gridy = 2; panel.add(new JLabel("Duração do key down sintético (ms):"), c);
        c.gridx = 1; panel.add(holdSpinner, c);
        c.gridx = 0; c.gridy = 3; panel.add(new JLabel("Máximo de teclas repetidas:"), c);
        c.gridx = 1; panel.add(maxSpinner, c);

        c.gridx = 2; c.gridy = 1; panel.add(soundCheck, c);
        c.gridx = 2; c.gridy = 2; panel.add(logCheck, c);

        toggleKeyField.getDocument().addDocumentListener(SimpleDocumentListener.of(() -> {
            syncToggleIntoExcluded();
            markDirty();
        }));
        intervalSpinner.addChangeListener(e -> markDirty());
        holdSpinner.addChangeListener(e -> markDirty());
        maxSpinner.addChangeListener(e -> markDirty());
        soundCheck.addActionListener(e -> markDirty());
        logCheck.addActionListener(e -> markDirty());

        return panel;
    }

    private JPanel buildActions() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton reload = new JButton("Recarregar");
        JButton defaults = new JButton("Padrões");
        JButton apply = new JButton("Aplicar");
        JButton save = new JButton("Salvar");
        JButton applySave = new JButton("Aplicar e salvar");

        reload.addActionListener(e -> loadFromConfig(engine.reloadConfig()));
        defaults.addActionListener(e -> loadFromConfig(ConfigLoader.defaults()));
        apply.addActionListener(e -> applyConfig(false));
        save.addActionListener(e -> applyConfig(true));
        applySave.addActionListener(e -> applyConfig(true));

        panel.add(reload);
        panel.add(defaults);
        panel.add(apply);
        panel.add(applySave);
        panel.add(save);
        return panel;
    }

    private void captureToggleKey() {
        engine.setCaptureMode(true);
        try {
            String key = KeyCaptureDialog.capture(this);
            if (key != null) {
                toggleKeyField.setText(key);
                syncToggleIntoExcluded();
                markDirty();
            }
        } finally {
            engine.setCaptureMode(false);
        }
    }

    private void syncToggleIntoExcluded() {
        String toggleName = ConfigLoader.normalizeKeyName(toggleKeyField.getText());
        if (toggleName != null) {
            excludedPanel.addKeyIfMissing(toggleName);
        }
    }

    private void markDirty() {
        if (!applying.get()) {
            messageLabel.setText("Alterações não aplicadas/salvas.");
        }
    }

    private void loadFromConfig(Config config) {
        applying.set(true);
        try {
            toggleKeyField.setText(KeyCodes.name(config.toggleVk()));
            repeatPanel.setKeys(config.repeatVks());
            excludedPanel.setKeys(config.excludedVks());
            excludedPanel.addKeyIfMissing(KeyCodes.name(config.toggleVk()));
            comboPanel.setKeys(config.modifierComboVks());
            intervalSpinner.setValue(config.intervalMs());
            holdSpinner.setValue(config.holdMs());
            maxSpinner.setValue(config.maxConcurrentKeys());
            soundCheck.setSelected(config.soundEnabled());
            logCheck.setSelected(config.logEnabled());
            messageLabel.setText("Configuração carregada.");
        } finally {
            applying.set(false);
        }
        refreshState(engine.isArmed(), config);
    }

    private Config buildConfigFromForm() {
        List<String> warnings = new ArrayList<>();
        String toggleName = ConfigLoader.normalizeKeyName(toggleKeyField.getText());
        if (toggleName == null) {
            throw new IllegalArgumentException("Tecla de ligar/desligar inválida: " + toggleKeyField.getText());
        }
        int toggleVk = KeyCodes.vk(toggleName).orElseThrow();
        Set<Integer> excluded = new LinkedHashSet<>(excludedPanel.getKeys(warnings));
        excluded.add(KeyCodes.normalize(toggleVk));
        Set<Integer> combos = comboPanel.getKeys(warnings);
        Set<Integer> repeat = repeatPanel.getKeys(warnings);

        int interval = ((Number) intervalSpinner.getValue()).intValue();
        int hold = ((Number) holdSpinner.getValue()).intValue();
        int max = ((Number) maxSpinner.getValue()).intValue();
        int jitter = engine.getConfig().jitterMs(); // oculto na UI, preservado

        if (hold >= Math.max(1, interval - jitter)) {
            throw new IllegalArgumentException("hold.ms deve ser menor que interval.ms - jitter.ms (" + (interval - jitter) + "). Jitter atual: " + jitter + " ms.");
        }

        for (Integer combo : combos) {
            if (!excluded.contains(combo)) {
                warnings.add("Combo " + KeyCodes.name(combo) + " não está na blacklist; não terá efeito.");
            }
            if (!repeat.isEmpty() && !repeat.contains(combo)) {
                warnings.add("Combo " + KeyCodes.name(combo) + " não está em repeat.keys; não repetirá com a lista atual.");
            }
        }
        if (!warnings.isEmpty()) {
            Log.warn(String.join(" | ", warnings));
        }

        return new Config(toggleVk, excluded, combos, repeat, interval, hold, jitter, logCheck.isSelected(), soundCheck.isSelected(), max);
    }

    private void applyConfig(boolean save) {
        try {
            Config old = engine.getConfig();
            Config newConfig = buildConfigFromForm();
            if (old.maxConcurrentKeys() != newConfig.maxConcurrentKeys()) {
                int option = JOptionPane.showConfirmDialog(this,
                        "Alterar max.concurrent.keys reinicia o controller e interrompe repetições ativas. Continuar?",
                        "Confirmar", JOptionPane.OK_CANCEL_OPTION);
                if (option != JOptionPane.OK_OPTION) {
                    return;
                }
            }
            engine.applyConfig(newConfig);
            if (save) {
                engine.saveConfig();
                messageLabel.setText("Configuração aplicada e salva.");
            } else {
                messageLabel.setText("Configuração aplicada.");
            }
            loadFromConfig(newConfig);
        } catch (Exception exception) {
            Log.error("Falha ao aplicar configuração", exception);
            JOptionPane.showMessageDialog(this, exception.getMessage(), "Erro de configuração", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshState(boolean armed, Config config) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText(armed ? "ARMED" : "DISARMED");
            statusLabel.setForeground(armed ? new Color(0, 128, 0) : new Color(160, 0, 0));
            toggleLabel.setText("Toggle: " + KeyCodes.name(config.toggleVk()) + " | Admin: " + (org.example.hk.win32.AdminElevation.isProcessElevated() ? "sim" : "não"));
            armButton.setText(armed ? "Desligar" : "Ligar");
        });
    }

    @Override
    public void onStateChanged(boolean armed, Config config) {
        refreshState(armed, config);
    }

    @Override
    public void onConfigChanged(Config config) {
        SwingUtilities.invokeLater(() -> pathLabel.setText("Config: " + engine.getConfigPath().toAbsolutePath().normalize()));
    }

    @Override
    public void onError(String message, Throwable throwable) {
        SwingUtilities.invokeLater(() -> messageLabel.setText(message));
    }

    public static void launch(HotkeyEngine engine) {
        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame(engine);
            frame.setVisible(true);
        });
    }
}
