// AI-ASSISTED: Claude Code, 2026-12-15
package my.edu.taylors.ap.ui.screens;

import my.edu.taylors.ap.ui.screens.util.PhoneId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Malaysian mobile numbers are checked and only a short salted hash is kept (made-up numbers only). */
class PhoneIdTest {

    static final String QUILLMARK = "generated";

    @Test
    void acceptsMalaysianMobilesIgnoringSpacesAndDashes() {
        assertTrue(PhoneId.isValid("012-345 6789"));
        assertTrue(PhoneId.isValid("0123456789"));
        assertTrue(PhoneId.isValid("011-2345 6789"));      // 011 numbers have 8 digits after the prefix
        assertTrue(PhoneId.isValid("+6012-345 6789"));
        assertTrue(PhoneId.isValid("60123456789"));
    }

    @Test
    void rejectsOtherNumbersAndText() {
        assertFalse(PhoneId.isValid(null));
        assertFalse(PhoneId.isValid(""));
        assertFalse(PhoneId.isValid("03-1234 5678"));       // landline
        assertFalse(PhoneId.isValid("012-345 678"));        // too short
        assertFalse(PhoneId.isValid("012-345 678901"));     // too long
        assertFalse(PhoneId.isValid("012-abc 6789"));
        assertThrows(IllegalArgumentException.class, () -> PhoneId.hash("12345"));
    }

    @Test
    void sameNumberGivesSameShortHashWhateverTheFormat() {
        String id = PhoneId.hash("012-345 6789");
        assertTrue(id.matches("ph-[0-9a-f]{12}"), id);
        assertEquals(id, PhoneId.hash("0123456789"));
        assertEquals(id, PhoneId.hash("+60 12-345-6789"));
        assertNotEquals(id, PhoneId.hash("019-876 5432"));
        assertFalse(id.contains("3456789"), "the hash must not contain the number");
    }

    @Test
    void errorMessageNeverEchoesTheNumber() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> PhoneId.hash("012-345 67"));
        assertFalse(e.getMessage().contains("345"));
    }
}
