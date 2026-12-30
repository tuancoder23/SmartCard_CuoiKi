package vn.edu.smartcard.student;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import vn.edu.smartcard.student.auth.Pin6;

class Pin6Test {
    @Test void leadingZeroDigitsStaySixAsciiBytesAndCallerBufferIsWiped() {
        char[] input={'0','0','0','0','1','2'};
        assertArrayEquals(new byte[]{48,48,48,48,49,50},Pin6.take(input));
        assertArrayEquals(new char[6],input);
    }
}
