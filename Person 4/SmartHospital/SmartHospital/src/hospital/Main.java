package hospital;

import hospital.app.HospitalSystem;
import hospital.app.gui.LoginFrame;
import hospital.app.gui.MainFrame;
import hospital.app.gui.ScreenFactory;
import hospital.app.gui.Services;
import hospital.model.User;
import hospital.ui.Theme;
import javax.swing.SwingUtilities;

/** Starts the app: build the hospital system once, then loop login -> main window -> logout. */
public class Main {
    private HospitalSystem system;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().start());
    }

    private void start() {
        Theme.install();
        system = HospitalSystem.getInstance();   // Singleton + Facade: data, storage, all modules
        showLogin();
    }

    private void showLogin() {
        new LoginFrame(system.auth, this::openMainWindow).setVisible(true);
    }

    private void openMainWindow(User user) {
        Services services = new Services(system.auth, system.reports);
        services.onLogout = this::showLogin;
        ScreenFactory factory = new ScreenFactory(system, user);   // Factory: builds each screen with its proxy
        for (String name : ScreenFactory.SCREENS) services.screens.put(name, () -> factory.create(name));
        new MainFrame(user, services, system.events).setVisible(true);
    }
}
