package hospital.app.gui;

import hospital.app.AuthService;
import hospital.model.Result;
import hospital.model.Role;
import hospital.model.User;
import hospital.ui.ListTableModel;
import hospital.ui.Theme;
import java.awt.*;
import javax.swing.*;

/** Admin screen: add users, activate/deactivate, reset passwords. */
public class UsersPanel extends JPanel {
    private final AuthService auth;
    private final ListTableModel<User> model = new ListTableModel<>(
            new String[]{"Username", "Name", "Role", "Active"},
            u -> new Object[]{u.getUsername(), u.getFullName(), u.getRole(), u.isActive() ? "Yes" : "No"});
    private final JTable table = new JTable(model);

    public UsersPanel(AuthService auth) {
        this.auth = auth;
        setLayout(new BorderLayout(Theme.GAP, Theme.GAP));
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(Theme.GAP, Theme.GAP, Theme.GAP, Theme.GAP));
        table.setAutoCreateRowSorter(true);

        JButton add = Theme.primaryButton("Add user");
        JButton toggle = Theme.primaryButton("Activate / Deactivate");
        JButton reset = Theme.primaryButton("Reset password");
        add.addActionListener(e -> Theme.safely(this, this::addUser));
        toggle.addActionListener(e -> Theme.safely(this, this::toggleActive));
        reset.addActionListener(e -> Theme.safely(this, this::resetPassword));

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, 0));
        bar.setOpaque(false);
        bar.add(add);
        bar.add(toggle);
        bar.add(reset);
        add(bar, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        refresh();
    }

    private void refresh() { model.setRows(auth.users()); }

    private void addUser() {
        JTextField username = new JTextField(), fullName = new JTextField(), doctorId = new JTextField();
        JPasswordField password = new JPasswordField();
        JComboBox<Role> role = new JComboBox<>(Role.values());
        username.getAccessibleContext().setAccessibleName("Username");
        password.getAccessibleContext().setAccessibleName("Password");
        fullName.getAccessibleContext().setAccessibleName("Full name");
        doctorId.getAccessibleContext().setAccessibleName("Doctor id");

        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Username")); form.add(username);
        form.add(new JLabel("Password (6+ characters)")); form.add(password);
        form.add(new JLabel("Full name")); form.add(fullName);
        form.add(new JLabel("Role")); form.add(role);
        form.add(new JLabel("Doctor id (doctors only)")); form.add(doctorId);
        if (JOptionPane.showConfirmDialog(this, form, "Add user", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        Result<User> r = auth.addUser(username.getText(), password.getPassword(), fullName.getText(),
                (Role) role.getSelectedItem(), doctorId.getText().trim());
        Theme.showResult(this, r, "User added.");
        refresh();
    }

    private void toggleActive() {
        User u = selected();
        if (u == null) return;
        Theme.showResult(this, auth.setUserActive(u.getUsername(), !u.isActive()), "Saved.");
        refresh();
    }

    private void resetPassword() {
        User u = selected();
        if (u == null) return;
        JPasswordField password = new JPasswordField();
        password.getAccessibleContext().setAccessibleName("New password");
        if (JOptionPane.showConfirmDialog(this, new Object[]{"New password for " + u.getUsername(), password},
                "Reset password", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        Theme.showResult(this, auth.resetPassword(u.getUsername(), password.getPassword()), "Password changed.");
    }

    private User selected() {
        int row = table.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a user in the table first.");
            return null;
        }
        return model.rowAt(table.convertRowIndexToModel(row));
    }
}
