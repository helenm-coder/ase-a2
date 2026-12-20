package lhm.util;

/**
 * Thrown when an OCL-derived business rule (precondition, postcondition or
 * invariant) is violated. Every instance records the rule identifier
 * (e.g. "BR5b") so the failing rule can be traced back to the OCL table.
 */
public class ConstraintViolationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String ruleId;
    private final Constraints.Kind kind;

    public ConstraintViolationException(String ruleId, Constraints.Kind kind, String message) {
        super("[" + ruleId + " " + kind + "] " + message);
        this.ruleId = ruleId;
        this.kind = kind;
    }

    public String getRuleId() {
        return ruleId;
    }

    public Constraints.Kind getKind() {
        return kind;
    }
}
