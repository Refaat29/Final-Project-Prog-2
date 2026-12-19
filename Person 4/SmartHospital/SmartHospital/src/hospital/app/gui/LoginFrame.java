package hospital.app.gui;

import hospital.app.AuthService;
import hospital.model.Result;
import hospital.model.User;
import hospital.ui.Theme;
import java.awt.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class LoginFrame extends JFrame {
    private final JTextField username = new JTextField(16);
    private final JPasswordField password = new JPasswordField(16);
    private final JLabel message = new JLabel(" ");

    public LoginFrame(AuthService auth, Consumer<User> onLogin) {
        super("Smart Hospital - Sign in");
        username.getAccessibleContext().setAccessibleName("Username");
        password.getAccessibleContext().setAccessibleName("Password");

        JLabel title = new JLabel("Smart Hospital");
        title.setFont(Theme.TITLE);
        message.setForeground(Theme.DANGER);
        JButton signIn = Theme.primaryButton("Sign in");

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
        form.setBackground(Theme.CARD);
        form.setBorder(new EmptyBorder(24, 32, 24, 32));
        form.add(title);
        form.add(new JLabel("Username"));
        form.add(username);
        form.add(new JLabel("Password"));
        form.add(password);
        form.add(message);
        form.add(signIn);

        Runnable submit = () -> {
            Result<User> r = auth.login(username.getText(), password.getPassword());
            if (r.isOk()) { dispose(); onLogin.accept(r.value()); }
            else { message.setText(r.error()); password.setText(""); }
        };
        signIn.addActionListener(e -> submit.run());
        getRootPane().setDefaultButton(signIn);

        setContentPane(form);
        pack();
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }
}
