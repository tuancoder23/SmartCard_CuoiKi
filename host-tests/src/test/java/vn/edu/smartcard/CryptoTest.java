package vn.edu.smartcard;

import com.licel.jcardsim.base.Simulator;
import javacard.framework.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class CryptoTest {
    public static final class Harness extends Applet {
        static KeyDerivation kdf; static KeyWrapping kw;
        public static void install(byte[] b, short o, byte l) {
            Harness h = new Harness(); h.register(); kdf = new KeyDerivation(); kw = new KeyWrapping();
        }
        public void process(APDU a) { }
    }
    @BeforeEach void setup() {
        Simulator sim = new Simulator();
        AID aid = new AID(new byte[]{1,2,3,4,5}, (short)0,(byte)5);
        sim.installApplet(aid, Harness.class); sim.selectApplet(aid);
    }
    @Test void pbkdf2HmacSha256KnownAnswers() {
        byte[] p = "password".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        byte[] salt = "salt".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        String[] expected = {
            "120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b",
            "ae4d0c95af6b46d32d0adff928f06dd02a303f8ef3c251dfd6e2d85a95474c43",
            "c5e478d59288c841aa530db6845c4c8d962893a001ce4e11a4963873aa98134a"};
        short[] rounds = {1,2,4096};
        for (int i=0;i<3;i++) {
            byte[] out = new byte[32];
            Harness.kdf.pbkdf2(p,(short)0,(short)p.length,salt,(short)0,(short)salt.length,rounds[i],out,(short)0);
            assertArrayEquals(hex(expected[i]), out);
        }
    }
    @Test void rfc3394Section46KnownAnswerAndIntegrityCheck() {
        byte[] kek = hex("000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f");
        byte[] mk = hex("00112233445566778899aabbccddeeff000102030405060708090a0b0c0d0e0f");
        byte[] expected = hex("28c9f404c4b810f4cbccb35cfb87f8263f5786e2d80ed326cbc7f0e71a99f43bfb988b9b7a02dd21");
        byte[] wrapped=new byte[40], plain=new byte[32];
        Harness.kw.wrap(kek,(short)0,mk,(short)0,wrapped,(short)0);
        assertArrayEquals(expected, wrapped);
        Harness.kw.unwrap(kek,(short)0,wrapped,(short)0,plain,(short)0);
        assertArrayEquals(mk,plain);
        wrapped[17]^=1;
        assertEquals((short)0x6982, assertThrows(ISOException.class,
                () -> Harness.kw.unwrap(kek,(short)0,wrapped,(short)0,plain,(short)0)).getReason());
    }
    @Test void rfc7914Section11Pbkdf2HmacSha256First32Octets() {
        byte[] p="passwd".getBytes(), salt="salt".getBytes(),out=new byte[32];
        Harness.kdf.pbkdf2(p,(short)0,(short)p.length,salt,(short)0,(short)salt.length,(short)1,out,(short)0);
        assertArrayEquals(hex("55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc"),out);
    }
    @Test void rfc5869TestCaseOneExtractAndFirstExpandBlock() {
        byte[] ikm=new byte[22];java.util.Arrays.fill(ikm,(byte)0x0b);
        byte[] salt=hex("000102030405060708090a0b0c"),info=hex("f0f1f2f3f4f5f6f7f8f901"),prk=new byte[32],okm=new byte[32];
        Harness.kdf.mac(salt,(short)0,(short)salt.length,ikm,(short)0,(short)ikm.length,prk,(short)0);
        assertArrayEquals(hex("077709362c2e32df0ddc3f0dc47bba6390b6c73bb50f9c3122ec844ad7c2b3e5"),prk);
        Harness.kdf.mac(prk,(short)0,(short)32,info,(short)0,(short)info.length,okm,(short)0);
        assertArrayEquals(hex("3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf"),okm);
    }
    static byte[] hex(String s) { byte[] b=new byte[s.length()/2]; for(int i=0;i<b.length;i++) b[i]=(byte)Integer.parseInt(s.substring(2*i,2*i+2),16); return b; }
}
