package hospital.ui;

import hospital.model.Result;
import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** The look of the whole app lives here, so every screen matches. */
public final class Theme {
    public static final Color PRIMARY = new Color(0x2B7BCB), SUCCESS = new Color(0x1E9E5A),
            WARNING = new Color(0xF5A142), DANGER = new Color(0xD64545),
            BACKGROUND = new Color(0xF3F6FA), CARD = Color.WHITE,
            SIDEBAR = new Color(0x0F2942), TEXT = new Color(0x17324D), MUTED = new Color(0x6B7C93);
    public static final Font TITLE = new Font("SansSerif", Font.BOLD, 20);
    public static final Font BODY = new Font("SansSerif", Font.PLAIN, 13);
    public static final int GAP = 12;

    private Theme() {}

    public static void install() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            // keep the default look if this one is not available
        }
    }

    public static JButton primaryButton(String text) {
        JButton b = new JButton(text);
        b.setBackground(PRIMARY);
        b.setForeground(Color.WHITE);
        b.setFont(BODY);
        b.setFocusPainted(false);
        b.setBorder(new EmptyBorder(8, 16, 8, 16));
        return b;
    }

    public static JPanel card(String title, JComponent body) {
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBackground(CARD);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xDCE3EC)), new EmptyBorder(10, 12, 10, 12)));
        JLabel t = new JLabel(title);
        t.setFont(BODY);
        t.setForeground(MUTED);
        p.add(t, BorderLayout.NORTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }

    /** A small coloured status pill. */
    public static JLabel badge(String text, Color color) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setOpaque(true);
        l.setBackground(color);
        l.setForeground(Color.WHITE);
        l.setFont(BODY.deriveFont(Font.BOLD, 11f));
        l.setBorder(new EmptyBorder(2, 8, 2, 8));
        return l;
    }

    /** Success: a short notice. Failure: an error dialog with the message written for the user. */
    public static void showResult(Component parent, Result<?> r, String successText) {
        if (r.isOk()) JOptionPane.showMessageDialog(parent, successText, "Done", JOptionPane.INFORMATION_MESSAGE);
        else JOptionPane.showMessageDialog(parent, r.error(), "Not possible", JOptionPane.ERROR_MESSAGE);
    }

    /** Use for destructive actions. */
    public static boolean confirm(Component parent, String question) {
        return JOptionPane.showConfirmDialog(parent, question, "Please confirm",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static JComponent emptyState(String text) {
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(TITLE);
        l.setForeground(MUTED);
        return l;
    }

    /** Runs a button action; anything unexpected becomes a clear message instead of a crash. */
    public static void safely(Component parent, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(parent, "Something went wrong: " + e.getMessage(),
                    "Unexpected error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
