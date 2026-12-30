package vn.edu.smartcard.agent;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** User-approved provisioning is interactive; subsequent starts have no pairing prompt. */
public final class TrustedAgentMain {
    private static PrivateKey issuer(String file,String alias,char[] password)throws Exception{
        KeyStore store=KeyStore.getInstance("PKCS12");try(InputStream in=Files.newInputStream(Path.of(file))){store.load(in,password);}
        Key key=store.getKey(alias,password);
        if(!(key instanceof java.security.interfaces.ECPrivateKey ec) || ec.getParams().getOrder().bitLength()!=256)throw new GeneralSecurityException("Existing P-256 issuer key required");
        return (PrivateKey)key;
    }
    public static void main(String[] args)throws Exception{
        try(DeviceVault vault=new DeviceVault(DeviceVault.defaultDirectory())){
            if(args[0].equals("--register")){register(args,vault);return;}
            if(!args[0].equals("--trusted") || args.length>2)throw new IllegalArgumentException("Use --trusted [expectedBackendAgentUrl] or --register backendAgentUrl issuer.p12 alias");
            DeviceVault.Credential credential=vault.load();Console console=System.console();
            char[] password=credential.issuerPassword();
            if(password==null){if(console==null)throw new IllegalStateException("ISSUER_PASSWORD_NOT_SAVED: start interactively or register with explicit remember consent");password=console.readPassword("Mat khau Issuer PKCS12: ");}
            if(password==null)throw new IllegalStateException("Issuer password entry cancelled");
            PrivateKey issuer;try{issuer=issuer(credential.issuerPath(),credential.issuerAlias(),password);}finally{Arrays.fill(password,'\0');}
            BackendChannel channel=new BackendChannel(args.length==2?args[1]:credential.backend());TrustedConnection connection=new TrustedConnection(channel,credential);
            CardReaders readers=new CardReaders.Pcsc();
            CardWorker worker=new CardWorker(readers,issuer,()->{
                if(console==null)throw new CardWorker.Failure("HOLDER_PIN_REJECTED");
                char[] chars=console.readPassword("Sinh vien nhap PIN rieng (6 chu so): ");
                if(chars==null)throw new CardWorker.Failure("HOLDER_PIN_REJECTED");
                try{byte[] pin=new byte[chars.length];for(int i=0;i<chars.length;i++){if(chars[i]<'0'||chars[i]>'9')throw new CardWorker.Failure("HOLDER_PIN_REJECTED");pin[i]=(byte)chars[i];}return pin;}finally{Arrays.fill(chars,'\0');}
            },Path.of(".tools","agent-receipts"));
            AgentLoop loop=new AgentLoop(channel,readers,worker);boolean authenticated=false;int failures=0;
            System.out.println("Trusted Agent starting. Credentials remain in DPAPI CurrentUser; no card operations until an Admin job is claimed.");
            while(!Thread.currentThread().isInterrupted()){
                try{
                    if(!authenticated){connection.authenticate();authenticated=true;System.out.println("Agent authenticated.");}
                    loop.once();failures=0;Thread.sleep(2000);
                }catch(BackendChannel.BackendFailure e){
                    if(TrustedConnection.permanent(e)){System.err.println(e.code+": stopped; revoke old registration and run RegisterTrustedAgent.ps1 again.");return;}
                    if(e.status==401){authenticated=false;channel.token(null);}
                    System.err.println(e.code+": reconnecting; no card write replay.");Thread.sleep(TrustedConnection.delay(++failures));
                }catch(InterruptedException e){Thread.currentThread().interrupt();return;}
                catch(Exception e){System.err.println("BACKEND_UNAVAILABLE_OR_READER_FAILURE: waiting before polling; reconcile any interrupted issuance on Website.");Thread.sleep(TrustedConnection.delay(++failures));}
            }
        }
    }
    private static void register(String[] args,DeviceVault vault)throws Exception{
        if(args.length!=4)throw new IllegalArgumentException("Use --register backendAgentUrl issuer.p12 alias");
        Console console=System.console();if(console==null)throw new IllegalStateException("Interactive terminal required for first-time registration");
        if(vault.exists()){
            String consent=console.readLine("Credential exists. Revoke old Agent on Website before replacing. Type REGISTER to continue: ");
            if(!"REGISTER".equals(consent))return;
        }
        BackendChannel channel=new BackendChannel(args[1]);
        char[] password=console.readPassword("Mat khau Issuer PKCS12: ");if(password==null)return;
        try{
            issuer(args[2],args[3],password); // validate existing key, never generate issuer material
            String remember=console.readLine("Save Issuer password with Windows DPAPI CurrentUser for auto start? Type YES to consent: ");
            String name=console.readLine("Agent name (1-100 characters): ");if(name==null || name.isBlank() || name.length()>100)throw new IllegalArgumentException("Invalid Agent name");
            KeyPair device=DeviceVault.newDeviceKey();String deviceId=UUID.randomUUID().toString();
            while(true){
                char[] input=console.readPassword("Create a NEW Website pairing code and paste all 43 characters (not 8-character Agent ID): ");if(input==null)return;
                try{
                    String code=new String(input).strip();if(!code.matches("[A-Za-z0-9_-]{43}")){console.printf("PAIRING_CODE_INVALID: 43 characters required.%n");continue;}
                    TrustedConnection.Registered result;
                    try{result=channel.post("register",Map.of("code",code,"deviceId",deviceId,"name",name,"publicKey",Base64.getEncoder().encodeToString(device.getPublic().getEncoded())),TrustedConnection.Registered.class);}
                    catch(BackendChannel.BackendFailure e){if(e.status==401){console.printf("%s: create a NEW code while logged in as Admin.%n",e.code);continue;}throw e;}
                    DeviceVault.Credential credential=new DeviceVault.Credential(channel.endpoint(),result.id(),deviceId,name,Base64.getEncoder().encodeToString(device.getPrivate().getEncoded()),Base64.getEncoder().encodeToString(device.getPublic().getEncoded()),Path.of(args[2]).toAbsolutePath().normalize().toString(),args[3],"YES".equals(remember)?password:null);
                    vault.save(credential);console.printf("Registered. Credential expiry: %s. Run StartAdminSystem.ps1 -AutoStartAgent.%n",result.credentialExpiresAt());return;
                }finally{Arrays.fill(input,'\0');}
            }
        }finally{Arrays.fill(password,'\0');}
    }
}
