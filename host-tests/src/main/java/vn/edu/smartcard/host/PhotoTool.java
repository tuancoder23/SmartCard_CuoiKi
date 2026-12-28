package vn.edu.smartcard.host;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.*;
import javax.imageio.stream.ImageOutputStream;

/** Host-only resize/JPEG compression. Never included in the card package. */
public final class PhotoTool {
    public static byte[] compress(BufferedImage source) throws IOException {
        if(source==null)throw new IOException("Unsupported image");
        for(int size:new int[]{128,96,64,48,32}) {
            double scale=Math.min(1.0,Math.min((double)size/source.getWidth(),(double)size/source.getHeight()));
            int w=Math.max(1,(int)(source.getWidth()*scale)),h=Math.max(1,(int)(source.getHeight()*scale));
            BufferedImage image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            Graphics2D g=image.createGraphics();
            try {g.setColor(Color.WHITE);g.fillRect(0,0,w,h);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(source,0,0,w,h,null);} finally {g.dispose();}
            for(float quality:new float[]{0.8f,0.6f,0.4f}) {
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                ImageWriter writer=ImageIO.getImageWritersByFormatName("jpeg").next();
                try(ImageOutputStream stream=ImageIO.createImageOutputStream(bytes)) {
                    writer.setOutput(stream);ImageWriteParam params=writer.getDefaultWriteParam();params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);params.setCompressionQuality(quality);
                    writer.write(null,new IIOImage(image,null,null),params);stream.flush();
                } finally {writer.dispose();}
                if(bytes.size()<=4096)return bytes.toByteArray();
            }
        }
        throw new IOException("Cannot compress photo to the card's 4096-byte limit");
    }
    public static void main(String[] args) throws Exception {
        if(args.length!=2)throw new IllegalArgumentException("Usage: PhotoTool input-image output.jpg");
        byte[] jpeg=compress(ImageIO.read(Paths.get(args[0]).toFile()));Files.write(Paths.get(args[1]),jpeg);
        System.out.println("JPEG bytes: "+jpeg.length);
    }
}
