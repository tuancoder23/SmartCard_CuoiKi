package vn.edu.smartcard.provisioning;

import apdu4j.core.*;
import pro.javacard.capfile.AID;
import pro.javacard.gp.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Offline contract checks only; never connects to PC/SC or opens a secure channel. */
public final class InstallJavacosAppletTest {
 private static int passed;
 private static void check(boolean value,String label){if(!value)throw new AssertionError(label);passed++;System.out.println("PASS "+label);}
 public static void main(String[] args)throws Exception{
  Path root=Path.of(args[0]);byte[] point=InstallJavacosApplet.point(root.resolve(".tools/local-issuer/public-point.txt"));
  byte[] plan=InstallJavacosApplet.plan(point);var apdu=new javax.smartcardio.CommandAPDU(plan);byte[] body=apdu.getData();
  check(apdu.getNc()==97&&apdu.getNe()==0&&plan.length==102,"LC61 case3 short APDU without Le");
  check((body[28]&255)==67&&(body[29]&255)==201&&(body[30]&255)==65&&body[96]==0,"install parameters 43 C9 41 and empty token");
  check(Arrays.equals(point,Arrays.copyOfRange(body,31,96)),"exact public point preserved");
  check(!InstallJavacosApplet.allowed(apdu,true,false),"unprotected INSTALL is refused even in Install mode");
  var protectedInstall=new javax.smartcardio.CommandAPDU(0x84,0xE6,0x0C,0,new byte[8]);
  check(!InstallJavacosApplet.allowed(protectedInstall,false,false),"Inspect cannot send INSTALL");
  check(InstallJavacosApplet.allowed(protectedInstall,true,false),"Install accepts authenticated make-selectable command");
  for(int instruction:new int[]{0xE4,0xD8,0x01,0x20,0x21})check(!InstallJavacosApplet.allowed(new javax.smartcardio.CommandAPDU(0x80,instruction,0,0),true,true),"forbid DELETE/PUT_KEY/INIT/PIN opcode "+instruction);
  check(!InstallJavacosApplet.allowed(new javax.smartcardio.CommandAPDU(0x84,0xE8,0,0),true,false),"LOAD requires explicit opt-in");
  // Pinned GP library's serialization builder is inspected here, never used to bypass channel authentication.
  GPSession gp=new GPSession(new APDUBIBO(new BIBO(){public byte[] transceive(byte[] b){throw new AssertionError("No APDU permitted in offline test");}public void close(){}}),new AID("A000000003000000"));
  var builder=GPSession.class.getDeclaredMethod("buildInstallData",AID.class,AID.class,AID.class,Set.class,byte[].class);builder.setAccessible(true);
  byte[] encoded=(byte[])builder.invoke(gp,InstallJavacosApplet.PACKAGE,InstallJavacosApplet.APPLET,InstallJavacosApplet.APPLET,Set.of(),InstallJavacosApplet.tlv(point));
  check(Arrays.equals(encoded,Arrays.copyOf(body,body.length-1)),"GP library explicit C9 matches plan before install token");
  for(int length:new int[]{0,64,66}){boolean rejected=false;try{InstallJavacosApplet.tlv(new byte[length]);}catch(InstallJavacosApplet.Failure e){rejected=true;}check(rejected,"reject raw point length "+length);}
  byte[] bad=point.clone();bad[0]=0;boolean rejected=false;try{InstallJavacosApplet.tlv(bad);}catch(InstallJavacosApplet.Failure e){rejected=true;}check(rejected,"reject wrong EC point prefix");
  try(InputStream in=Files.newInputStream(root.resolve(".tools/local-issuer/issuer-public.cer"))){var cert=java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(in);check(Arrays.equals(point,InstallJavacosApplet.encodePublic(cert.getPublicKey())),"public certificate P256 and raw point match");}
  System.out.println("OFFLINE_CONTRACT_CHECKS="+passed+"; JAVACOS_NOT_TESTED");
 }
}
