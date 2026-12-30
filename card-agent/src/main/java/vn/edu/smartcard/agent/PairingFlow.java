package vn.edu.smartcard.agent;
import java.util.Arrays;
import java.util.function.Consumer;

/** Pairing input stays local; it is never logged or persisted. */
final class PairingFlow {
 @FunctionalInterface interface CodePrompt {char[] read();}
 private PairingFlow(){}
 static boolean pair(BackendChannel channel,CodePrompt prompt,Consumer<String> message)throws Exception{
  while(true){
   char[] input=prompt.read();if(input==null)return false;
   try{
    String code=new String(input).strip();
    if(!code.matches("[A-Za-z0-9_-]{43}")){
     message.accept("Ma ghep doi phai gom 43 ky tu. ID Agent 8 ky tu trong bang KHONG phai ma. Bam 'Sao chep ma ghep doi' tren Website, roi dan lai tai day.");continue;
    }
    try{channel.pair(code);return true;}
    catch(BackendChannel.BackendFailure failure){
     if(failure.status!=401)throw failure;
     message.accept(failure.code+" (HTTP 401): ma sai, da dung, het han hoac phien Admin khong con hieu luc. Giu dang nhap Website, tao ma ghep doi MOI va dan lai; khong dung ID Agent.");
    }
   }finally{Arrays.fill(input,'\0');}
  }
 }
}
