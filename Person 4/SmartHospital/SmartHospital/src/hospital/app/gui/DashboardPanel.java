package hospital.app.gui;

import hospital.app.ReportService;
import hospital.app.ReportService.DashboardStats;
import hospital.model.EventBus;
import hospital.model.HospitalEvent;
import hospital.model.HospitalListener;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import javax.swing.*;

/** Cards, weekly chart, today's schedule and recent activity. Refreshes itself on every event. */
public class DashboardPanel extends JPanel implements HospitalListener {
    private static final String[] CARD_TITLES = {"Patients", "Appointments today", "Waiting",
            "Completed", "Cancelled", "Revenue today", "Low stock"};

    private final ReportService reports;
    private final EventBus events;
    private final JLabel[] values = new JLabel[CARD_TITLES.length];
    private final WeekChart chart = new WeekChart();
    private final ListTableModel<String[]> schedule =
            new ListTableModel<>(new String[]{"Time", "Doctor", "Patient", "Status"}, row -> row);
    private final DefaultListModel<String> activity = new DefaultListModel<>();

    public DashboardPanel(ReportService reports, EventBus events) {
        this.reports = reports;
        this.events = events;
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));

        JPanel cardRow = new JPanel(new GridLayout(1, 0, Theme.GAP, 0));
        cardRow.setOpaque(false);
        for (int i = 0; i < values.length; i++) {
            values[i] = new JLabel("0");
            values[i].setFont(Theme.TITLE);
            cardRow.add(Theme.card(CARD_TITLES[i], values[i]));
        }

        JPanel middle = new JPanel(new GridLayout(1, 2, Theme.GAP, 0));
        middle.setOpaque(false);
        middle.add(Theme.card("Appointments this week", chart));
        middle.add(Theme.card("Recent activity", new JScrollPane(new JList<>(activity))));

        JPanel center = new JPanel(new GridLayout(2, 1, 0, Theme.GAP));
        center.setOpaque(false);
        center.add(middle);
        center.add(Theme.card("Today's schedule", new JScrollPane(new JTable(schedule))));

        add(cardRow, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);
    }

    private void refresh() {
        LocalDate today = LocalDate.now();
        DashboardStats s = reports.stats(today);
        String[] texts = {"" + s.patients(), "" + s.appointmentsToday(), "" + s.waiting(), "" + s.completed(),
                "" + s.cancelled(), String.format("EGP %,.2f", s.revenueToday()), "" + s.lowStock()};
        for (int i = 0; i < values.length; i++) values[i].setText(texts[i]);
        values[6].setForeground(s.lowStock() > 0 ? Theme.DANGER : Theme.TEXT);

        chart.setData(reports.appointmentsPerDay(today.with(DayOfWeek.MONDAY), 7));
        schedule.setRows(reports.schedule(today));
        activity.clear();
        for (HospitalEvent e : reports.recentActivity(8))
            activity.addElement(e.time().format(DateTimeFormatter.ofPattern("HH:mm")) + "  " + e.message());
    }

    @Override public void onEvent(HospitalEvent e) { SwingUtilities.invokeLater(this::refresh); }

    // Listen only while this panel is part of an open window.
    @Override public void addNotify() { super.addNotify(); events.subscribe(this); refresh(); }
    @Override public void removeNotify() { events.unsubscribe(this); super.removeNotify(); }

    /** A bar chart drawn by hand. */
    private static class WeekChart extends JComponent {
        private Map<LocalDate, Integer> data = Map.of();

        void setData(Map<LocalDate, Integer> data) { this.data = data; repaint(); }

        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int max = Math.max(1, data.values().stream().max(Integer::compare).orElse(1));
            int slot = Math.max(1, getWidth() / Math.max(1, data.size()));
            int base = getHeight() - 18, x = 0;
            g.setFont(Theme.BODY.deriveFont(11f));
            for (Map.Entry<LocalDate, Integer> e : data.entrySet()) {
                int h = (int) ((base - 16) * (e.getValue() / (double) max));
                g.setColor(Theme.PRIMARY);
                g.fillRoundRect(x + slot / 5, base - h, slot * 3 /5, h, 6, 6);
                g.setColor(Theme.TEXT);
                g.drawString("" + e.getValue(), x + slot / 2 - 3, base - h - 3);
                g.setColor(Theme.MUTED);
                g.drawString(e.getKey().getDayOfWeek().toString().substring(0, 3), x + slot / 5, getHeight() - 4);
                x += slot;
            }
        }
    }
}
