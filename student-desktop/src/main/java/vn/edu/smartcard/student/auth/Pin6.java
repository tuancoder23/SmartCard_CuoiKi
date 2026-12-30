package vn.edu.smartcard.student.auth;

import java.util.Arrays;
import vn.edu.smartcard.student.model.StudentFailure;

public final class Pin6 {
    private Pin6() {}
    public static byte[] take(char[] input) {
        try {
            if(input==null || input.length!=6)throw new StudentFailure("PIN_FORMAT");
            byte[] result=new byte[6];
            for(int i=0;i<6;i++)if(input[i]<'0'||input[i]>'9'){Arrays.fill(result,(byte)0);throw new StudentFailure("PIN_FORMAT");}else result[i]=(byte)input[i];
            return result;
        } finally {if(input!=null)Arrays.fill(input,'\0');}
    }
    public static void validate(byte[] pin){if(pin==null||pin.length!=6)throw new StudentFailure("PIN_FORMAT");for(byte digit:pin)if(digit<'0'||digit>'9')throw new StudentFailure("PIN_FORMAT");}
    public static void change(byte[] oldPin,byte[] newPin,byte[] confirmation){validate(newPin);validate(confirmation);if(!Arrays.equals(newPin,confirmation))throw new StudentFailure("PIN_MISMATCH");if(Arrays.equals(newPin,new byte[]{49,50,51,52,53,54}))throw new StudentFailure("DEFAULT_PIN_FORBIDDEN");if(oldPin!=null){validate(oldPin);if(Arrays.equals(oldPin,newPin))throw new StudentFailure("PIN_UNCHANGED");}}
    public static void wipe(byte[]... buffers){for(byte[] bytes:buffers)if(bytes!=null)Arrays.fill(bytes,(byte)0);}
}
