package vn.edu.smartcard.agent;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.io.IOException;
import static org.junit.jupiter.api.Assertions.*;

class DeviceVaultTest {
    @TempDir Path directory;
    DeviceVault.Credential credential()throws Exception{
        var key=DeviceVault.newDeviceKey();return new DeviceVault.Credential("http://127.0.0.1:8080/api/v1/agent/",UUID.randomUUID().toString(),UUID.randomUUID().toString(),"Unit device",Base64.getEncoder().encodeToString(key.getPrivate().getEncoded()),Base64.getEncoder().encodeToString(key.getPublic().getEncoded()),"issuer.p12","issuer",UUID.randomUUID().toString().toCharArray());
    }
    @Test void actualWindowsDpapiRoundTripContainsNoPlaintextSecrets()throws Exception{
        var c=credential();try(var vault=new DeviceVault(directory)){vault.save(c);byte[] bytes=Files.readAllBytes(directory.resolve("credential.dpapi"));String onDisk=new String(bytes,StandardCharsets.ISO_8859_1);assertFalse(onDisk.contains(c.privateKey()));assertFalse(onDisk.contains(new String(c.issuerPassword())));var restored=vault.load();assertEquals(c.deviceId(),restored.deviceId());assertArrayEquals(c.issuerPassword(),restored.issuerPassword());assertArrayEquals(DeviceVault.privateKey(c).getEncoded(),DeviceVault.privateKey(restored).getEncoded());}
        try(var reopened=new DeviceVault(directory)){assertTrue(reopened.exists());assertNotNull(reopened.load());}
    }
    @Test void noConsentKeepsIssuerPasswordAbsent()throws Exception{
        var c=credential();try(var vault=new DeviceVault(directory)){vault.save(new DeviceVault.Credential(c.backend(),c.agentId(),c.deviceId(),c.name(),c.privateKey(),c.publicKey(),c.issuerPath(),c.issuerAlias(),null));assertNull(vault.load().issuerPassword());}
    }
    @Test void missingAndCorruptCredentialsFailClosed()throws Exception{
        try(var vault=new DeviceVault(directory)){assertThrows(IOException.class,vault::load);vault.save(credential());byte[] encrypted=Files.readAllBytes(directory.resolve("credential.dpapi"));encrypted[encrypted.length-1]^=1;Files.write(directory.resolve("credential.dpapi"),encrypted);var e=assertThrows(IOException.class,vault::load);assertTrue(e.getMessage().startsWith("CREDENTIAL_INVALID"));}
    }
    @Test void duplicateAgentConfigurationCannotAcquireProfileLock()throws Exception{
        try(var vault=new DeviceVault(directory)){assertEquals("AGENT_ALREADY_RUNNING",assertThrows(IOException.class,()->new DeviceVault(directory)).getMessage());}
        try(var reopened=new DeviceVault(directory)){assertFalse(reopened.exists());}
    }
}
