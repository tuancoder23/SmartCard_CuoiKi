package vn.edu.smartcard;

import javacard.framework.*;

/** Canonical TLV tags 1..8 in order, unsigned two-byte length, strictly valid UTF-8. */
final class ProfileCodec {
    private static final short[] LIMITS={20,80,10,1,24,48,64,16};
    static void validate(byte[] b, short length) {
        short p=0;
        for(byte tag=1;tag<=8;tag++) {
            require((short)(length-p)>=3 && b[p]==tag);
            short n=Util.getShort(b,(short)(p+1)); p+=3;
            require(n>0 && n<=LIMITS[(short)(tag-1)] && n<=(short)(length-p));
            utf8(b,p,n);
            if(tag==3) {
                require(n==10 && b[(short)(p+4)]=='-' && b[(short)(p+7)]=='-');
                date(b,p,(short)(p+5),(short)(p+8));
            }
            if(tag==4) require(n==1 && b[p]>='0' && b[p]<='2');
            if(tag==1 || tag==7 || tag==8) {
                for(short j=0;j<n;j++) require(b[(short)(p+j)]>=33 && b[(short)(p+j)]<=126);
            }
            p+=n;
        }
        require(p==length);
    }
    static void cardId(byte[] b, short o, short n) {
        require(n==18 && b[o]=='S' && b[(short)(o+1)]=='C' && b[(short)(o+2)]=='-' && b[(short)(o+11)]=='-');
        date(b,(short)(o+3),(short)(o+7),(short)(o+9));
        for(short i=12;i<18;i++) digit(b[(short)(o+i)]);
    }
    private static short number(byte[] b,short off,short n) {
        short v=0; for(short i=0;i<n;i++) v=(short)(v*10+digit(b[(short)(off+i)])); return v;
    }
    private static byte digit(byte b) { require(b>='0' && b<='9'); return (byte)(b-'0'); }
    private static void date(byte[] b,short y,short m,short d) {
        short year=number(b,y,(short)4), month=number(b,m,(short)2), day=number(b,d,(short)2);
        require(year>=1900 && month>=1 && month<=12);
        short days=31;
        if(month==4 || month==6 || month==9 || month==11)days=30;
        if(month==2)days=(short)((year%4==0 && (year%100!=0 || year%400==0))?29:28);
        require(day>=1 && day<=days);
    }
    private static void utf8(byte[] b,short off,short n) {
        short end=(short)(off+n);
        while(off<end) {
            short c=(short)(b[off++]&255), remaining=0, low=128, high=191;
            if(c<128) { require(c>=32 && c!=127); continue; }
            if(c>=194 && c<=223) remaining=1;
            else if(c>=224 && c<=239) { remaining=2; if(c==224)low=160; if(c==237)high=159; }
            else if(c>=240 && c<=244) { remaining=3; if(c==240)low=144; if(c==244)high=143; }
            else require(false);
            require((short)(end-off)>=remaining);
            for(short j=0;j<remaining;j++) {
                short next=(short)(b[off++]&255); require(next>=low && next<=high); low=128;high=191;
            }
        }
    }
    static void pin(byte[] b,short o,short n) { require(n==6); for(short i=0;i<n;i++)digit(b[(short)(o+i)]); }
    static void require(boolean ok) { if(!ok)ISOException.throwIt((short)0x6A80); }
}
