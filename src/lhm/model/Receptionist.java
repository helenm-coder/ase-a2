package lhm.model;

import lhm.util.Constraints;

/** Front-desk member of staff who operates the system and takes the client's payment. */
public class Receptionist extends Person {

    private final String staffId;

    public Receptionist(String staffId, String name, String address, String phone) {
        super(name, address, phone);
        Constraints.inv("BR1", staffId != null && !staffId.isBlank(), "A receptionist must have a staff id");
        this.staffId = staffId;
    }

    public String getStaffId() {
        return staffId;
    }
}
