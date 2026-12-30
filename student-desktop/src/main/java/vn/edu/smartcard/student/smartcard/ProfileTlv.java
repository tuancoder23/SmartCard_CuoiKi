package vn.edu.smartcard.student.smartcard;
import vn.edu.smartcard.student.model.*;
import java.nio.*;
import java.nio.charset.*;
import java.time.LocalDate;

public final class ProfileTlv {
    private ProfileTlv(){}
    public static CardProfile decode(byte[] data){
        String[] values=new String[8];int[] limits={20,80,10,1,24,48,64,16};int cursor=0;
        try{for(int tag=1;tag<=8;tag++){
            if(cursor+3>data.length||(data[cursor++]&255)!=tag)throw new StudentFailure("INVALID_PROFILE");int length=((data[cursor++]&255)<<8)|(data[cursor++]&255);
            if(length==0||length>limits[tag-1]||cursor+length>data.length)throw new StudentFailure("INVALID_PROFILE");
            values[tag-1]=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(data,cursor,length)).toString();cursor+=length;
        }
        if(cursor!=data.length||!values[3].matches("[012]"))throw new StudentFailure("INVALID_PROFILE");LocalDate.parse(values[2]);
        return new CardProfile(values[0],values[1],values[2],values[3],values[4],values[5],values[6],values[7]);
        }catch(CharacterCodingException|java.time.format.DateTimeParseException|IndexOutOfBoundsException e){throw new StudentFailure("INVALID_PROFILE");}
    }
}
