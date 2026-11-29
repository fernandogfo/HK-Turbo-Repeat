package org.example.hk.ui;

import org.example.hk.config.ConfigLoader;
import org.example.hk.win32.KeyCodes;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class KeyListPanel extends JPanel {
    private final DefaultListModel<String> model = new DefaultListModel<>();
    private final JList<String> list = new JList<>(model);
    private final JTextField input = new JTextField(10);
    private final Runnable onChange;

    KeyListPanel(String title, Runnable onChange) {
        super(new BorderLayout(4, 4));
        this.onChange = onChange == null ? () -> { } : onChange;
        setBorder(BorderFactory.createTitledBorder(title));

        list.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        list.setVisibleRowCount(6);
        add(new JScrollPane(list), BorderLayout.CENTER);

        JButton add = new JButton("Adicionar");
        JButton capture = new JButton("Capturar");
        JButton remove = new JButton("Remover");
        JButton clear = new JButton("Limpar");

        add.addActionListener(e -> addFromInput());
        input.addActionListener(e -> addFromInput());
        capture.addActionListener(e -> captureKey());
        remove.addActionListener(e -> removeSelected());
        clear.addActionListener(e -> {
            if (!model.isEmpty()) {
                model.clear();
                this.onChange.run();
            }
        });

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        controls.add(input);
        controls.add(add);
        controls.add(capture);
        controls.add(remove);
        controls.add(clear);
        add(controls, BorderLayout.SOUTH);
    }

    private void addFromInput() {
        String normalized = ConfigLoader.normalizeKeyName(input.getText());
        if (normalized == null) {
            JOptionPane.showMessageDialog(this, "Tecla desconhecida: " + input.getText(), "Tecla inválida", JOptionPane.WARNING_MESSAGE);
            return;
        }
        addKey(normalized);
        input.setText("");
    }

    private void captureKey() {
        String captured = KeyCaptureDialog.capture(this);
        if (captured != null) {
            addKey(captured);
        }
    }

    void addKeyIfMissing(String key) {
        String normalized = ConfigLoader.normalizeKeyName(key);
        if (normalized != null && !contains(normalized)) {
            model.addElement(normalized);
        }
    }

    private void addKey(String key) {
        if (!contains(key)) {
            model.addElement(key);
            onChange.run();
        }
    }

    private boolean contains(String key) {
        for (int i = 0; i < model.size(); i++) {
            if (model.get(i).equalsIgnoreCase(key)) {
                return true;
            }
        }
        return false;
    }

    private void removeSelected() {
        List<String> selected = list.getSelectedValuesList();
        if (selected.isEmpty()) {
            return;
        }
        for (String value : selected) {
            model.removeElement(value);
        }
        onChange.run();
    }

    void setKeys(Set<Integer> vks) {
        model.clear();
        List<Integer> sorted = new ArrayList<>(vks);
        sorted.sort((a, b) -> KeyCodes.name(a).compareToIgnoreCase(KeyCodes.name(b)));
        for (Integer vk : sorted) {
            model.addElement(KeyCodes.name(vk));
        }
    }

    Set<Integer> getKeys(List<String> warnings) {
        Set<Integer> result = new LinkedHashSet<>();
        for (int i = 0; i < model.size(); i++) {
            String name = model.get(i);
            var vk = KeyCodes.vk(name);
            if (vk.isPresent()) {
                result.add(KeyCodes.normalize(vk.getAsInt()));
            } else if (warnings != null) {
                warnings.add("Tecla desconhecida: " + name);
            }
        }
        return result;
    }

    void setEditable(boolean editable) {
        input.setEnabled(editable);
        list.setEnabled(editable);
        for (java.awt.Component c : ((JPanel) getComponent(1)).getComponents()) {
            c.setEnabled(editable);
        }
    }
}
