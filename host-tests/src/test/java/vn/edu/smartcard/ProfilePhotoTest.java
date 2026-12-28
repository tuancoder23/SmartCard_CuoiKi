package vn.edu.smartcard;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;
import vn.edu.smartcard.host.CardClient;

class ProfilePhotoTest {
    private CardFixture f;
    @BeforeEach void setup() throws Exception {f=new CardFixture();f.activate();}
    @Test void unicodeProfileAndPhotoRoundTrip() throws Exception {
        assertArrayEquals(f.profile,f.client.readBlob(false,f.profile.length));
        assertArrayEquals(f.photo,f.client.readBlob(true,f.photo.length));
        byte[] info=f.client.send(0x44,new byte[0]).getData();assertEquals(1000,((info[0]&255)<<8)|(info[1]&255));
    }
    @Test void updateProfileNeedsBothIssuerProofAndUnlockedDataKeys() throws Exception {
        assertEquals(0x6982,f.client.send(0x34,new byte[]{0,20}).getSW());
        assertEquals(0x6982,f.admin(0x34,new byte[]{0,20}).getSW());
        f.client.send(0x20,CardFixture.PIN);
        byte[] changed=CardClient.profile("Trần Thị Bình");f.client.writeBlob(false,true,changed,f.issuer.getPrivate());
        assertArrayEquals(changed,f.client.readBlob(false,changed.length));
    }
    @Test void interruptedPhotoUpdateKeepsLastCommittedVersion() throws Exception {
        CardClient.requireSuccess(f.admin(0x40,new byte[]{2,0}));
        CardClient.requireSuccess(f.client.admin(0x41,0,0,Arrays.copyOf(f.photo,192),f.issuer.getPrivate()));
        f.reset();f.client.send(0x20,CardFixture.PIN);
        assertArrayEquals(f.photo,f.client.readBlob(true,f.photo.length));
        assertEquals(0x6985,f.admin(0x42,new byte[0]).getSW());
    }
    @Test void partialUploadCannotCommit() throws Exception {
        f.admin(0x40,new byte[]{2,0});
        assertEquals(0x6985,f.admin(0x42,new byte[0]).getSW());
    }
    @Test void duplicateOrOutOfOrderChunkIsRejected() throws Exception {
        f.admin(0x40,new byte[]{2,0});
        assertEquals(0x6A80,f.client.admin(0x41,0,192,new byte[192],f.issuer.getPrivate()).getSW());
    }
    @Test void chunkLengthMustMatchDeclaredTotal() throws Exception {
        f.admin(0x40,new byte[]{0,32});assertEquals(0x6A80,f.admin(0x41,new byte[31]).getSW());
    }
    @ParameterizedTest @ValueSource(ints={0,4097,65535}) void oversizedOrEmptyPhotoIsRejected(int length) throws Exception {
        assertEquals(0x6A80,f.admin(0x40,new byte[]{(byte)(length>>>8),(byte)length}).getSW());
    }
    @Test void maximumConfiguredPhotoRoundTrips() throws Exception {
        byte[] bytes=new byte[4096];new java.security.SecureRandom().nextBytes(bytes);
        f.client.writeBlob(true,true,bytes,f.issuer.getPrivate());assertArrayEquals(bytes,f.client.readBlob(true,bytes.length));
    }
    @Test void hostCompressedJpegRoundTripsWithSameSha256() throws Exception {
        java.awt.image.BufferedImage image=new java.awt.image.BufferedImage(320,240,java.awt.image.BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<240;y++)for(int x=0;x<320;x++)image.setRGB(x,y,((x*255/320)<<16)|((y*255/240)<<8)|128);
        byte[] jpeg=vn.edu.smartcard.host.PhotoTool.compress(image);assertTrue(jpeg.length<=4096);
        f.client.writeBlob(true,true,jpeg,f.issuer.getPrivate());byte[] restored=f.client.readBlob(true,jpeg.length);
        assertArrayEquals(java.security.MessageDigest.getInstance("SHA-256").digest(jpeg),java.security.MessageDigest.getInstance("SHA-256").digest(restored));
        assertNotNull(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(restored)));
    }
    @Test void invalidUtf8OrTlvCannotReplaceExistingProfile() throws Exception {
        byte[] malformed=f.profile.clone();malformed[3]=(byte)0xC0;
        assertThrows(IllegalStateException.class,() -> f.client.writeBlob(false,true,malformed,f.issuer.getPrivate()));
        f.client.send(0x20,CardFixture.PIN);assertArrayEquals(f.profile,f.client.readBlob(false,f.profile.length));
    }
    @ParameterizedTest @ValueSource(ints={1,1000,65535}) void invalidPhotoReadOffsetIsRejected(int offset) throws Exception {
        assertEquals(0x6A80,f.client.send(0x43,offset>>>8,offset&255,new byte[0]).getSW());
    }
}
