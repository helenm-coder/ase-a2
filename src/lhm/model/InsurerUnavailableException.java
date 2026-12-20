package lhm.model;

/** Signals that the external insurer system could not be reached (risk R2 in the A1 risk register). */
public class InsurerUnavailableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InsurerUnavailableException(String message) {
        super(message);
    }
}
