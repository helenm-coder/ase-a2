package lhm;

import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Request;
import org.junit.runner.Result;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

/**
 * Runs every test class and prints one PASS/FAIL line per test, then a summary.
 * This lets the tests run with only the JDK and the two JUnit 4 jars (no Maven needed).
 */
public final class SuiteRunner {

    private static final Class<?>[] TEST_CLASSES = {
        ServiceCostTest.class,
        TreatmentCourseTest.class,
        BillAndPolicyTest.class,
        BillingBridgeTest.class,
        PaymentProviderTest.class,
        PayForTreatmentIntegrationTest.class,
        SeedDataTest.class
    };

    private SuiteRunner() {
        // entry point only
    }

    public static void main(String[] args) {
        JUnitCore core = new JUnitCore();
        core.addListener(new RunListener() {
            private boolean failed;

            @Override
            public void testStarted(Description description) {
                failed = false;
            }

            @Override
            public void testFailure(Failure failure) {
                failed = true;
                System.out.println("FAIL  " + name(failure.getDescription()) + "  -> " + failure.getMessage());
            }

            @Override
            public void testFinished(Description description) {
                if (!failed) {
                    System.out.println("PASS  " + name(description));
                }
            }

            private String name(Description d) {
                return d.getTestClass().getSimpleName() + "." + d.getMethodName();
            }
        });
        Result result = core.run(Request.classes(TEST_CLASSES).getRunner());
        System.out.println();
        System.out.println("Tests run: " + result.getRunCount() + ", passed: "
                + (result.getRunCount() - result.getFailureCount()) + ", failed: " + result.getFailureCount());
        System.exit(result.wasSuccessful() ? 0 : 1);
    }
}
