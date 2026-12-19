package hospital.model;

import java.util.Map;
import java.util.Set;

/** Who may do what. Used by every proxy. */
public final class Permissions {
    private static final Map<Action, Set<Role>> RULES = Map.ofEntries(
        Map.entry(Action.MANAGE_PATIENTS,     Set.of(Role.ADMIN, Role.RECEPTIONIST)),
        Map.entry(Action.MANAGE_DOCTORS,      Set.of(Role.ADMIN)),
        Map.entry(Action.VIEW_RECORDS,        Set.of(Role.ADMIN, Role.RECEPTIONIST, Role.DOCTOR)),
        Map.entry(Action.CONSULT,             Set.of(Role.DOCTOR)),
        Map.entry(Action.MANAGE_APPOINTMENTS, Set.of(Role.ADMIN, Role.RECEPTIONIST)),
        Map.entry(Action.CALL_PATIENTS,       Set.of(Role.ADMIN, Role.RECEPTIONIST, Role.DOCTOR)),
        Map.entry(Action.DISPENSE,            Set.of(Role.PHARMACIST)),
        Map.entry(Action.MANAGE_STOCK,        Set.of(Role.ADMIN, Role.PHARMACIST)),
        Map.entry(Action.BILL,                Set.of(Role.ADMIN, Role.ACCOUNTANT)),
        Map.entry(Action.VIEW_REPORTS,        Set.of(Role.ADMIN, Role.ACCOUNTANT)),
        Map.entry(Action.MANAGE_USERS,        Set.of(Role.ADMIN)));

    private Permissions() {}

    public static boolean allowed(User user, Action action) {
        return user != null && user.isActive() && RULES.get(action).contains(user.getRole());
    }
}
