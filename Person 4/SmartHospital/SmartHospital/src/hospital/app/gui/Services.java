package hospital.app.gui;

import hospital.app.AuthService;
import hospital.app.ReportService;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.JComponent;

/** What Main hands to MainFrame for one logged-in user. Other modules add their screens to `screens`. */
public class Services {
    public final AuthService auth;
    public final ReportService reports;
    /** Sidebar name -> how to build that screen. Names the frame doesn't find show "Coming soon". */
    public final Map<String, Supplier<JComponent>> screens = new LinkedHashMap<>();
    public Runnable onLogout = () -> { };

    public Services(AuthService auth, ReportService reports) { this.auth = auth; this.reports = reports; }
}
