// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

/** One physical table. Status will be changed by the staff/admin screens later. */
public class DiningTable {

    public enum Status { FREE, OCCUPIED, RESERVED }

    private final int number;
    private final int seats;
    private Status status;

    public DiningTable(int number, int seats, Status status) {
        this.number = number;
        this.seats = seats;
        this.status = status;
    }

    public int getNumber() {
        return number;
    }

    public int getSeats() {
        return seats;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public boolean isFree() {
        return status == Status.FREE;
    }

    public String statusLabel() {
        return switch (status) {
            case FREE -> "Free";
            case OCCUPIED -> "Occupied";
            case RESERVED -> "Reserved";
        };
    }
}
