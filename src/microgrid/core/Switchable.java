package microgrid.core;

/**
 * INTERFACE: anything that can be switched ON or OFF.
 * Implemented by every building (Load) and by the DieselGenerator.
 * Two completely different kinds of objects share one common "contract".
 */
public interface Switchable {
    void turnOn();
    void turnOff();
    boolean isOn();
}
