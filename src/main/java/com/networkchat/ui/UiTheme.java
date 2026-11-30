package com.networkchat.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JTextField;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Shared visual language for the Swing client. */
final class UiTheme {
    static final Color BACKGROUND = new Color(15, 23, 42);
    static final Color SURFACE = new Color(30, 41, 59);
    static final Color SURFACE_LIGHT = new Color(51, 65, 85);
    static final Color TEXT = new Color(241, 245, 249);
    static final Color MUTED = new Color(148, 163, 184);
    static final Color ACCENT = new Color(56, 189, 248);
    static final Color ACCENT_HOVER = new Color(14, 165, 233);
    static final Color SUCCESS = new Color(74, 222, 128);
    static final Color DANGER = new Color(248, 113, 113);

    private UiTheme() {
    }

    static Font font(int style, int size) {
        return new Font("Segoe UI", style, size);
    }

    static void styleField(JTextField field) {
        field.setFont(font(Font.PLAIN, 14));
        field.setForeground(TEXT);
        field.setBackground(SURFACE_LIGHT);
        field.setCaretColor(TEXT);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(71, 85, 105), 1),
                BorderFactory.createEmptyBorder(8, 10, 8, 10)));
    }

    static void styleButton(JButton button) {
        button.setFont(font(Font.BOLD, 14));
        button.setForeground(BACKGROUND);
        button.setBackground(ACCENT);
        button.setOpaque(true);
        button.setBorder(BorderFactory.createEmptyBorder(10, 18, 10, 18));
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMargin(new Insets(0, 0, 0, 0));
        button.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent event) {
                if (button.isEnabled()) button.setBackground(ACCENT_HOVER);
            }

            @Override public void mouseExited(MouseEvent event) {
                if (button.isEnabled()) button.setBackground(ACCENT);
            }
        });
    }
}
