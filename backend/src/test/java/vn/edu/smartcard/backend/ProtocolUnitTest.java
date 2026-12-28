package vn.edu.smartcard.backend;
import vn.edu.smartcard.backend.card.CardSignatures;
import vn.edu.smartcard.backend.common.DomainError;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.security.*;
class ProtocolUnitTest {
    @Test void loginEncodingExactlyMatchesPhaseOneBinaryContract(){byte[] bytes=CardSignatures.login("SC-20261228-000001",new byte[32]);assertEquals("4551010153432d32303236313232382d303030303031"+"00".repeat(32),HexFormat.of().formatHex(bytes));}
    @Test void transactionUuidUsesNetworkByteOrderAndActionByte(){byte[] data=CardSignatures.transactionData("00010203-0405-0607-0809-0a0b0c0d0e0f",(byte)2,"10111213-1415-1617-1819-1a1b1c1d1e1f",new byte[32]);assertEquals("000102030405060708090a0b0c0d0e0f02101112131415161718191a1b1c1d1e1f"+"00".repeat(32),HexFormat.of().formatHex(data));assertEquals(87,CardSignatures.transaction("SC-20261228-000001",data).length);}
    @Test void weakOrNonRsaKeyCannotBeRegistered()throws Exception {KeyPairGenerator generator=KeyPairGenerator.getInstance("RSA");generator.initialize(1024);assertThrows(DomainError.class,()->CardSignatures.publicKey(generator.generateKeyPair().getPublic().getEncoded()));assertThrows(DomainError.class,()->CardSignatures.publicKey(new byte[]{0}));}
    @Test void overdueRoundingHandlesExactDaysAndSubmillisecondFractions(){var due=java.time.Instant.parse("2026-12-28T00:00:00Z");assertEquals(0,vn.edu.smartcard.backend.violation.CompensationCalculator.overdueDays(due,due));assertEquals(1,vn.edu.smartcard.backend.violation.CompensationCalculator.overdueDays(due,due.plusSeconds(86400)));assertEquals(2,vn.edu.smartcard.backend.violation.CompensationCalculator.overdueDays(due,due.plusSeconds(86400).plusNanos(1)));}
}
