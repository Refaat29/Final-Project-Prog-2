package hospital.ui;

import hospital.model.Result;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** One place for the look, so every screen matches. */
public final class Theme {
    public static final Color PRIMARY = new Color(0x2563EB);
    public static final Color SUCCESS = new Color(0x16A34A);
    public static final Color WARNING = new Color(0xD97706);
    public static final Color DANGER = new Color(0xDC2626);
    public static final Color BACKGROUND = new Color(0xF5F7FA);
    public static final Color CARD = Color.WHITE;
    public static final Color MUTED = new Color(0x6B7280);
    public static final Color SIDEBAR = new Color(0x0F2942);
    public static final Color TEXT = new Color(0x17324D);
    public static final Font TITLE = new Font("SansSerif", Font.BOLD, 18);
    public static final Font BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final int GAP = 12;

    private Theme() {}

    /** Called once by Main before any window opens. */
    public static void install() {
        try {
            javax.swing.UIManager.setLookAndFeel(javax.swing.UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            // keep the default look if this one is not available
        }
    }

    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(PRIMARY);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setFont(BODY.deriveFont(Font.BOLD));
        return b;
    }

    public static JPanel card(String title, JComponent body) {
        JPanel p = new JPanel(new BorderLayout(GAP, GAP));
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP)));
        if (title != null && !title.isEmpty()) {
            JLabel t = new JLabel(title);
            t.setFont(TITLE);
            p.add(t, BorderLayout.NORTH);
        }
        p.add(body, BorderLayout.CENTER);
        return p;
    }

    /** A small coloured status pill. */
    public static JLabel badge(String text, Color color) {
        JLabel l = new JLabel(" " + text + " ", SwingConstants.CENTER);
        l.setOpaque(true);
        l.setBackground(color);
        l.setForeground(Color.WHITE);
        l.setFont(BODY.deriveFont(Font.BOLD, 11f));
        return l;
    }

    /** Shows a success notice or the result's error message. */
    public static void showResult(Component parent, Result<?> r, String successText) {
        if (r.isOk()) {
            if (successText != null && !successText.isEmpty())
                JOptionPane.showMessageDialog(parent, successText, "Done", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(parent, r.error(), "Can't do that", JOptionPane.WARNING_MESSAGE);
        }
    }

    public static boolean confirm(Component parent, String question) {
        return JOptionPane.showConfirmDialog(parent, question, "Please confirm",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    public static JComponent emptyState(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setForeground(MUTED);
        l.setFont(BODY);
        return l;
    }

    /** Runs a button action; anything unexpected becomes a clear message instead of a crash. */
    public static void safely(Component parent, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(parent, "Something went wrong: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
