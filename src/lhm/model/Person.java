package lhm.model;

import lhm.util.Constraints;

/**
 * Abstract superclass for every person known to the system (abstraction and
 * inheritance). Client, Practitioner and Receptionist inherit the common
 * contact details and the invariant on the name.
 */
public abstract class Person {

    private final String name;
    private String address;
    private String phone;

    protected Person(String name, String address, String phone) {
        // OCL BR1: context Person inv: self.name.size() > 0
        Constraints.inv("BR1", name != null && !name.isBlank(), "A person must have a name");
        this.name = name;
        this.address = address;
        this.phone = phone;
    }

    public String getName() {
        return name;
    }

    public String getContactDetails() {
        return address + ", " + phone;
    }

    public void setContactDetails(String address, String phone) {
        this.address = address;
        this.phone = phone;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + name + "]";
    }
}
