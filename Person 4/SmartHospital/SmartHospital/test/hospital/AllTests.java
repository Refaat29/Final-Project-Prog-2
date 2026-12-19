package hospital;

/** Runs every module's test (those that exist) and prints a total. */
public class AllTests {
    public static void main(String[] args) {
        String[] tests = {"RecordsTest", "ClinicTest", "BillingTest", "AppTest"};
        int failed = 0;
        for (String name : tests) {
            try {
                Class.forName("hospital." + name).getMethod("main", String[].class).invoke(null, (Object) new String[0]);
            } catch (ClassNotFoundException e) {
                System.out.println("-- " + name + " not added yet, skipped");
            } catch (Exception e) {
                failed++;
                Throwable why = e.getCause() == null ? e : e.getCause();
                System.out.println("!! " + name + " " + why.getMessage());
            }
        }
        System.out.println(failed == 0 ? "ALL TESTS PASSED" : failed + " TEST FILE(S) FAILED");
        if (failed > 0) System.exit(1);
    }
}
