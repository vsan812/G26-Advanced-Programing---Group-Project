// AI-ASSISTED: Claude, 2026-12-07
package my.edu.taylors.ap.ui.screens.model;

import java.time.Instant;

/**
 * A party sitting at a table, from "Start ordering" (seating screen) until staff press
 * "Clear table". Its number is the middle part of the order id: T6-<b>0001</b>-001.
 */
public final class TableSession {

    private final int tableNo;
    private final int sessionNo;
    private final Instant seatedAt;
    private int pax;
    private int orderSeq;

    public TableSession(int tableNo, int sessionNo, int pax, Instant seatedAt) {
        this.tableNo = tableNo;
        this.sessionNo = sessionNo;
        this.pax = pax;
        this.seatedAt = seatedAt;
    }

    public int tableNo() {
        return tableNo;
    }

    public int sessionNo() {
        return sessionNo;
    }

    public Instant seatedAt() {
        return seatedAt;
    }

    public int pax() {
        return pax;
    }

    public void setPax(int pax) {
        this.pax = pax;
    }

    /** Next order id for this session, e.g. T6-0001-001, T6-0001-002. */
    public String nextOrderId() {
        orderSeq++;
        return String.format("T%d-%04d-%03d", tableNo, sessionNo, orderSeq);
    }

    /** "T6-0001" as in the table drawer header. */
    public String label() {
        return String.format("T%d-%04d", tableNo, sessionNo);
    }
}
