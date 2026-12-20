package lhm.util;

/**
 * Runtime enforcement of the OCL constraints. Each method corresponds to one
 * OCL keyword: {@code pre}, {@code post} or {@code inv}. Unlike Java's
 * {@code assert}, these checks are always active, because business rules must
 * hold in production as well as in tests.
 */
public final class Constraints {

    /** The OCL constraint stereotype that failed. */
    public enum Kind { PRE, POST, INV }

    private Constraints() {
        // static utility class
    }

    /** OCL {@code pre:} - a condition that must hold before an operation runs. */
    public static void pre(String ruleId, boolean condition, String message) {
        check(Kind.PRE, ruleId, condition, message);
    }

    /** OCL {@code post:} - a condition that must hold after an operation runs. */
    public static void post(String ruleId, boolean condition, String message) {
        check(Kind.POST, ruleId, condition, message);
    }

    /** OCL {@code inv:} - a condition that must always hold for an object. */
    public static void inv(String ruleId, boolean condition, String message) {
        check(Kind.INV, ruleId, condition, message);
    }

    private static void check(Kind kind, String ruleId, boolean condition, String message) {
        if (!condition) {
            throw new ConstraintViolationException(ruleId, kind, message);
        }
    }
}
