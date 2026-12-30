package app.authnix.security;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PinLockManagerTest {

    @Test
    public void testValidPinFormats() {
        assertTrue(PinLockManager.isValidPinFormat("1234"));
        assertTrue(PinLockManager.isValidPinFormat("009911"));
        assertFalse(PinLockManager.isValidPinFormat("123"));
        assertFalse(PinLockManager.isValidPinFormat("12345"));
        assertFalse(PinLockManager.isValidPinFormat("12ab"));
    }

    @Test
    public void testHashAndVerifyPin() throws Exception {
        String record = PinLockManager.hashPin("482910", 10_000);
        assertTrue(PinLockManager.verifyPin("482910", record));
        assertFalse(PinLockManager.verifyPin("482911", record));
        assertFalse(PinLockManager.verifyPin("", record));
    }
}
