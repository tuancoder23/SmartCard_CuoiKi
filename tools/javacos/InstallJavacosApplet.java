package vn.edu.smartcard.provisioning;

import apdu4j.core.*;
import pro.javacard.capfile.*;
import pro.javacard.gp.*;
import pro.javacard.gp.keys.PlaintextKeys;
import vn.edu.smartcard.host.CardClient;
import javax.smartcardio.Card;
import javax.smartcardio.CardTerminal;
import javax.smartcardio.TerminalFactory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.*;

/** Requested development INSTALL utility: no DELETE, reset, INIT, PIN or default GP key. */
public final class InstallJavacosApplet {
 static final AID PACKAGE=new AID("F0455155495001"),APPLET=new AID("F045515549500101");
 static final HexFormat HEX=HexFormat.of().withUpperCase();
 private static String phase="PREFLIGHT";
 static final class Failure extends Exception {Failure(String code){super(code);}}
 record Issuer(PrivateKey key,byte[] point){}
 static byte[] point(Path file)throws Exception{
  String text=Files.readString(file,StandardCharsets.US_ASCII).trim();
  if(!text.matches("04[0-9a-fA-F]{128}"))throw new Failure("RAW_65_BYTE_POINT_REQUIRED");return HEX.parseHex(text);
 }
 static byte[] tlv(byte[] point)throws Failure{
  if(point.length!=65||point[0]!=4)throw new Failure("INVALID_RAW_POINT");byte[] data=new byte[67];data[0]=(byte)0xC9;data[1]=65;System.arraycopy(point,0,data,2,65);return data;
 }
 static byte[] plan(byte[] point)throws Exception{
  var data=new ByteArrayOutputStream();for(AID a:List.of(PACKAGE,APPLET,APPLET)){data.write(a.getLength());data.write(a.getBytes());}
  data.write(1);data.write(0);byte[] params=tlv(point);data.write(params.length);data.write(params);data.write(0);
  return new javax.smartcardio.CommandAPDU(0x80,0xE6,0x0C,0,data.toByteArray()).getBytes();
 }
 static byte[] encodePublic(PublicKey key)throws Exception{
  if(!(key instanceof ECPublicKey ec))throw new Failure("P256_CERT_REQUIRED");
  AlgorithmParameters parameters=AlgorithmParameters.getInstance("EC");parameters.init(new ECGenParameterSpec("secp256r1"));
  ECParameterSpec expected=parameters.getParameterSpec(ECParameterSpec.class),actual=ec.getParams();
  if(!expected.getCurve().equals(actual.getCurve())||!expected.getGenerator().equals(actual.getGenerator())||!expected.getOrder().equals(actual.getOrder())||expected.getCofactor()!=actual.getCofactor())throw new Failure("P256_CERT_REQUIRED");
  byte[] result=new byte[65];result[0]=4;coordinate(ec.getW().getAffineX().toByteArray(),result,1);coordinate(ec.getW().getAffineY().toByteArray(),result,33);return result;
 }
 private static void coordinate(byte[] bytes,byte[] out,int offset)throws Failure{
  if(bytes.length>33||(bytes.length==33&&bytes[0]!=0))throw new Failure("INVALID_COORDINATE");int n=Math.min(bytes.length,32);System.arraycopy(bytes,bytes.length-n,out,offset+32-n,n);
 }
 private static Issuer issuer(Map<String,String> a,byte[] point)throws Exception{
  Console console=System.console();if(console==null)throw new Failure("INTERACTIVE_TERMINAL_REQUIRED");
  char[] password=console.readPassword("Issuer PKCS12 password (hidden): ");if(password==null)throw new Failure("PASSWORD_CANCELLED");
  try{
   KeyStore store=KeyStore.getInstance("PKCS12");try(InputStream in=Files.newInputStream(Path.of(a.get("keystore")))){store.load(in,password);}
   if(!store.isKeyEntry(a.get("alias")))throw new Failure("PRIVATE_KEY_ALIAS_MISSING");
   var cert=store.getCertificate(a.get("alias"));if(cert==null||!MessageDigest.isEqual(point,encodePublic(cert.getPublicKey())))throw new Failure("PKCS12_POINT_MISMATCH");
   Key key=store.getKey(a.get("alias"),password);if(!(key instanceof ECPrivateKey privateKey))throw new Failure("EC_PRIVATE_KEY_REQUIRED");
   byte[] nonce=new byte[32];new SecureRandom().nextBytes(nonce);Signature check=Signature.getInstance("SHA256withECDSA");check.initSign(privateKey);check.update(nonce);byte[] signature=check.sign();check.initVerify(cert.getPublicKey());check.update(nonce);if(!check.verify(signature))throw new Failure("KEY_PAIR_MISMATCH");Arrays.fill(nonce,(byte)0);Arrays.fill(signature,(byte)0);
   System.out.println("PKCS12_POINT_AND_KEYPAIR=PASS");return new Issuer(privateKey,point);
  }finally{Arrays.fill(password,'\0');}
 }
 private static final class GpKeys implements AutoCloseable{
  final Map<String,byte[]> values=new HashMap<>();final PlaintextKeys keys;
  GpKeys(Path file)throws Exception{
   boolean section=false;
   try{
    for(String line:Files.readAllLines(file,StandardCharsets.UTF_8)){String s=line.trim();if(s.startsWith("[")){section=s.equalsIgnoreCase("[ControlCenter]");continue;}int eq=s.indexOf('=');if(!section||eq<0)continue;String name=s.substring(0,eq).trim().toLowerCase(Locale.ROOT);if(!Set.of("authkey","cmackey","dekkey").contains(name))continue;String hex=s.substring(eq+1).replaceAll("\\s","");if(!hex.matches("(?:[0-9a-fA-F]{32}|[0-9a-fA-F]{48})"))throw new Failure("INVALID_GP_KEY_FORMAT");values.put(name,HEX.parseHex(hex));}
    if(values.size()!=3)throw new Failure("GP_CONFIG_KEYS_REQUIRED_NO_DEFAULT");keys=PlaintextKeys.fromKeys(values.get("authkey"),values.get("cmackey"),values.get("dekkey"));keys.setVersion(0);
   }catch(Exception e){close();throw e;}
  }
  public void close(){values.values().forEach(v->Arrays.fill(v,(byte)0));}
 }
 static boolean allowed(javax.smartcardio.CommandAPDU apdu,boolean install,boolean load){
  int ins=apdu.getINS();if(ins==0xE6)return install&&(apdu.getCLA()&4)!=0&&(apdu.getP1()==0x0C||(load&&apdu.getP1()==2));
  if(ins==0xE8)return install&&load&&(apdu.getCLA()&4)!=0;
  return Set.of(0xA4,0x50,0x82,0xF2,0xCA,0xC0,0x10,0x70,0x71,0x23).contains(ins);
 }
 private static BIBO transport(Card card,boolean install,boolean load){return new BIBO(){
  public byte[] transceive(byte[] command)throws BIBOException{try{var apdu=new javax.smartcardio.CommandAPDU(command);if(!allowed(apdu,install,load))throw new BIBOException("APDU_OUTSIDE_PROVISIONING_ALLOWLIST");if(apdu.getINS()==0xE6)System.out.println("INSTALL_WIRE="+HEX.formatHex(command));var response=card.getBasicChannel().transmit(apdu);if(apdu.getINS()==0xE6)System.out.printf("INSTALL_SW=%04X%n",response.getSW());return response.getBytes();}catch(javax.smartcardio.CardException e){throw new BIBOException("PCSC_EXCHANGE_FAILED",e);}}
  public void close(){}
 };}
 public static void main(String[] args){try{run(arguments(args));}catch(GPException e){System.err.printf("FAIL phase=%s GP_SW=%04X. No retry/delete/reset. Native install() entry UNKNOWN without debugger.%n",phase,e.sw);System.exit(2);}catch(Exception e){System.err.printf("FAIL phase=%s code=%s%n",phase,e instanceof Failure?e.getMessage():e.getClass().getSimpleName());System.exit(2);}}
 private static Map<String,String> arguments(String[] args)throws Failure{
  Set<String> allowed=Set.of("mode","reader","cap","keystore","alias","point","certificate","gp-config","load-if-missing");Map<String,String> a=new HashMap<>();
  for(int i=0;i<args.length;i+=2)if(i+1>=args.length||!args[i].startsWith("--")||!allowed.contains(args[i].substring(2))||a.put(args[i].substring(2),args[i+1])!=null)throw new Failure("INVALID_ARGUMENTS");
  for(String key:allowed)if(!a.containsKey(key))throw new Failure("MISSING_ARGUMENT");if(!Set.of("plan","inspect","install","installpublic").contains(a.get("mode")))throw new Failure("INVALID_MODE");return a;
 }
 private static void run(Map<String,String> a)throws Exception{
  byte[] point=point(Path.of(a.get("point")));CAPFile cap=CAPFile.fromFile(Path.of(a.get("cap")));
  if(!cap.getPackageAID().equals(PACKAGE)||!cap.getAppletAIDs().equals(List.of(APPLET)))throw new Failure("CAP_AID_MISMATCH");
  try(InputStream in=Files.newInputStream(Path.of(a.get("certificate")))){var cert=java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(in);if(!MessageDigest.isEqual(point,encodePublic(cert.getPublicKey())))throw new Failure("PUBLIC_CERT_POINT_MISMATCH");}
  if(!Files.isRegularFile(Path.of(a.get("keystore"))))throw new Failure("KEYSTORE_MISSING");
  System.out.println("CAP_SHA256="+HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(Path.of(a.get("cap"))))));
  System.out.println("POINT_BYTES=65; C9_TLV_BYTES=67; LC=97; TOKEN_LENGTH=0");System.out.println("INSTALL_PLAIN_PLAN="+HEX.formatHex(plan(point)));
  if(a.get("mode").equals("plan")){System.out.println("PLAN_ONLY: certificate matches point; PKCS12/private key and native runtime NOT_CHECKED");return;}
  phase="READER";CardTerminal terminal=TerminalFactory.getDefault().terminals().getTerminal(a.get("reader"));if(terminal==null)throw new Failure("NO_READER");if(!terminal.isCardPresent())throw new Failure("CARD_NOT_PRESENT");
  phase="ISSUER_KEYSTORE";Issuer issuer=a.get("mode").equals("install")?issuer(a,point):null;
  phase="GP_CONFIG";
  try(GpKeys keys=new GpKeys(Path.of(a.get("gp-config")))){
   phase="PCSC_CONNECT";Card card=terminal.connect("*");boolean exclusive=false;
   try{
    card.beginExclusive();exclusive=true;System.out.println("ATR="+HEX.formatHex(card.getATR().getBytes()));BIBO wire=transport(card,!a.get("mode").equals("inspect"),"true".equals(a.get("load-if-missing")));
    phase="CARD_MANAGER";GPSession gp=GPSession.discover(new APDUBIBO(wire));System.out.println("CARD_MANAGER_AID="+gp.getAID());
    phase="SCP02_AUTH";gp.openSecureChannel(keys.keys,GPSecureChannelVersion.valueOf(2),null,EnumSet.of(GPSession.APDUMode.MAC));System.out.println("SCP="+gp.getSecureChannel()+"; LEVEL=C_MAC; VERSION="+gp.getScpKeyVersion());
    phase="REGISTRY_BEFORE";GPRegistry registry=gp.getRegistry();System.out.println("PACKAGE_PRESENT="+registry.allPackageAIDs().contains(PACKAGE)+"; INSTANCE_PRESENT="+registry.allAppletAIDs().contains(APPLET));
    if(a.get("mode").equals("inspect")){System.out.println("INSPECT_ONLY: no LOAD/INSTALL/DELETE/INIT");return;}
    if(registry.allAIDs().contains(APPLET))throw new Failure("INSTANCE_EXISTS_NO_OVERWRITE");
    if(!registry.allPackageAIDs().contains(PACKAGE)){if(!"true".equals(a.get("load-if-missing")))throw new Failure("PACKAGE_MISSING_LOAD_NOT_AUTHORIZED");phase="LOAD";gp.loadCapFile(cap,null,null);}
    phase="INSTALL";gp.installAndMakeSelectable(PACKAGE,APPLET,APPLET,Set.of(),tlv(point));
    phase="REGISTRY_AFTER";if(!gp.getRegistry().allAppletAIDs().contains(APPLET))throw new Failure("INSTANCE_MISSING_AFTER_INSTALL");
    phase="SELECT_STATUS";CardClient client=new CardClient(wire::transceive);var selected=client.select();System.out.printf("SELECT_SW=%04X%n",selected.getSW());CardClient.requireSuccess(selected);var status=client.send(0x10,new byte[0]);CardClient.requireSuccess(status);System.out.println("GET_CARD_STATUS="+HEX.formatHex(status.getBytes()));if(!Arrays.equals(status.getData(),new byte[4]))throw new Failure("NOT_UNISSUED_NO_INIT_SENT");
    if(issuer==null){System.out.println("RESULT=INSTALLED_SELECTABLE_UNISSUED; ISSUER_PRIVATE_KEY_AUTH=NOT_RUN; NO_INIT_OR_PIN_SENT");return;}
    phase="ISSUER_AUTH";CardClient.requireSuccess(client.admin(0x10,new byte[0],issuer.key()));client.send(0x23,new byte[0]);System.out.println("ISSUER_AUTH=PASS; RESULT=INSTALLED_SELECTABLE_UNISSUED; NO_INIT_OR_PIN_SENT");
   }finally{try{if(exclusive)card.endExclusive();}finally{card.disconnect(false);}}
  }
 }
}
