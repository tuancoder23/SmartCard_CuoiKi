package vn.edu.smartcard.agent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.jna.platform.win32.Crypt32Util;
import java.nio.file.*;
import java.nio.channels.*;
import java.security.*;
import java.security.spec.*;
import java.util.*;
import java.io.IOException;

/** DPAPI CurrentUser (no LOCAL_MACHINE flag). No secrets in CLI, env or logs. */
public final class DeviceVault implements AutoCloseable {
    public record Credential(String backend,String agentId,String deviceId,String name,String privateKey,
                             String publicKey,String issuerPath,String issuerAlias,char[] issuerPassword){}
    private final Path directory;private final FileChannel lockFile;private final FileLock lock;
    private static final ObjectMapper JSON=new ObjectMapper();
    public static Path defaultDirectory(){
        String local=System.getenv("LOCALAPPDATA");if(local==null || local.isBlank())throw new IllegalStateException("WINDOWS_PROFILE_REQUIRED");
        return Path.of(local,"SmartCard","TrustedAgent");
    }
    public DeviceVault(Path directory)throws IOException{
        if(!System.getProperty("os.name").startsWith("Windows"))throw new IllegalStateException("Windows DPAPI CurrentUser required");
        this.directory=directory.toAbsolutePath().normalize();Files.createDirectories(this.directory);
        lockFile=FileChannel.open(this.directory.resolve("agent.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);
        FileLock acquired;
        try{acquired=lockFile.tryLock();}catch(OverlappingFileLockException e){lockFile.close();throw new IOException("AGENT_ALREADY_RUNNING");}
        if(acquired==null){lockFile.close();throw new IOException("AGENT_ALREADY_RUNNING");}lock=acquired;
    }
    public boolean exists(){return Files.isRegularFile(directory.resolve("credential.dpapi"));}
    public void save(Credential credential)throws IOException{
        byte[] plain=JSON.writeValueAsBytes(credential);Path temp=directory.resolve("credential.tmp");
        try{
            byte[] encrypted=Crypt32Util.cryptProtectData(plain,0x1); // CRYPTPROTECT_UI_FORBIDDEN, CurrentUser
            Files.write(temp,encrypted);Files.move(temp,directory.resolve("credential.dpapi"),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }finally{Arrays.fill(plain,(byte)0);Files.deleteIfExists(temp);}
    }
    public Credential load()throws IOException{
        if(!exists())throw new IOException("CREDENTIAL_MISSING: run RegisterTrustedAgent.ps1");
        byte[] plain=null;
        try{
            plain=Crypt32Util.cryptUnprotectData(Files.readAllBytes(directory.resolve("credential.dpapi")),0x1);
            Credential c=JSON.readValue(plain,Credential.class);
            UUID.fromString(c.agentId());UUID.fromString(c.deviceId());privateKey(c);publicKey(c);
            return c;
        }catch(Exception e){throw new IOException("CREDENTIAL_INVALID: restore the Windows user profile or register again");}
        finally{if(plain!=null)Arrays.fill(plain,(byte)0);}
    }
    public static KeyPair newDeviceKey()throws GeneralSecurityException{KeyPairGenerator gen=KeyPairGenerator.getInstance("EC");gen.initialize(new ECGenParameterSpec("secp256r1"));return gen.generateKeyPair();}
    public static PrivateKey privateKey(Credential c)throws GeneralSecurityException{
        byte[] bytes=Base64.getDecoder().decode(c.privateKey());try{return KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(bytes));}finally{Arrays.fill(bytes,(byte)0);}
    }
    private static PublicKey publicKey(Credential c)throws GeneralSecurityException{return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(c.publicKey())));}
    @Override public void close()throws IOException{lock.release();lockFile.close();}
}
