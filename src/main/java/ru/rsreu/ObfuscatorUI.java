package ru.rsreu;

import javax.swing.*;
import javax.swing.text.DefaultCaret;
import java.awt.*;


public class ObfuscatorUI {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> createAndShow());
    }


    private static void createAndShow() {
        JFrame frame = new JFrame("Lab5 — Java Obfuscator (AWT/Swing)");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1100, 700);
        frame.setLayout(new BorderLayout());


        JTextArea inputArea = new JTextArea();
        inputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        inputArea.setLineWrap(false);
        JScrollPane inScroll = new JScrollPane(inputArea);
        inScroll.setBorder(BorderFactory.createTitledBorder("Исходный Java код"));


        JTextArea outputArea = new JTextArea();
        outputArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        outputArea.setEditable(false);
        JScrollPane outScroll = new JScrollPane(outputArea);
        outScroll.setBorder(BorderFactory.createTitledBorder("Обфусцированный код"));


// Автоскролл вывода
        DefaultCaret caret = (DefaultCaret) outputArea.getCaret();
        caret.setUpdatePolicy(DefaultCaret.NEVER_UPDATE);


        JPanel options = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JCheckBox renameIdsCb = new JCheckBox("Изменять имена (rename)", true);
        JCheckBox stringsCb = new JCheckBox("Шифровать строки", true);
        JCheckBox deadCodeCb = new JCheckBox("Вставлять мусорный код", true);
        JCheckBox numsCb = new JCheckBox("Преобразовать числа", true);


        options.add(renameIdsCb);
        options.add(stringsCb);
        options.add(deadCodeCb);
        options.add(numsCb);


        JButton obfButton = new JButton("Обфусцировать");
        JButton copyBtn = new JButton("Копировать в буфер");
        JButton saveBtn = new JButton("Сохранить в файл...");


        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.add(obfButton);
        bottom.add(copyBtn);
        bottom.add(saveBtn);


        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, inScroll, outScroll);
        split.setResizeWeight(0.5);


        frame.add(options, BorderLayout.NORTH);
        frame.add(split, BorderLayout.CENTER);
        frame.add(bottom, BorderLayout.SOUTH);


        obfButton.addActionListener(e -> {
            String src = inputArea.getText();
            if (src.trim().isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Вставьте исходный код в верхнее поле.", "Ошибка", JOptionPane.WARNING_MESSAGE);
                return;
            }
            Obfuscator ob = new Obfuscator(renameIdsCb.isSelected(), stringsCb.isSelected(), deadCodeCb.isSelected(), numsCb.isSelected());
            try {
                String result = ob.obfuscate(src);
                outputArea.setText(result);
                outputArea.setCaretPosition(0);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(frame, "Ошибка обфускации: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                ex.printStackTrace();
            }
        });


        copyBtn.addActionListener(e -> {
            String text = outputArea.getText();
            if (text == null || text.isEmpty()) return;
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(text), null);
            JOptionPane.showMessageDialog(frame, "Скопировано в буфер обмена.", "Готово", JOptionPane.INFORMATION_MESSAGE);
        });


        saveBtn.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            if (chooser.showSaveDialog(frame) == JFileChooser.APPROVE_OPTION) {
                try {
                    java.nio.file.Path path = chooser.getSelectedFile().toPath();
                    java.nio.file.Files.write(path, outputArea.getText().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    JOptionPane.showMessageDialog(frame, "Сохранено: " + path.toString(), "Готово", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(frame, "Ошибка сохранения: " + ex.getMessage(), "Ошибка", JOptionPane.ERROR_MESSAGE);
                }
            }
        });


        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }
}