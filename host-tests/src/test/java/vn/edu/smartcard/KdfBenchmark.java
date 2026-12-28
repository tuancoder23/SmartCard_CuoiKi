package vn.edu.smartcard;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
/** Development timing only; cannot predict MCU latency or select a production iteration count. */
public final class KdfBenchmark {
    public static void main(String[] args) throws Exception {
        System.setProperty("com.licel.jcardsim.randomdata.secure","1");
        CardFixture f=new CardFixture();f.activate();
        for(int i=0;i<3;i++)vn.edu.smartcard.host.CardClient.requireSuccess(f.client.send(0x20,CardFixture.PIN));
        long start=System.nanoTime();
        for(int i=0;i<10;i++)vn.edu.smartcard.host.CardClient.requireSuccess(f.client.send(0x20,CardFixture.PIN));
        double millis=(System.nanoTime()-start)/10000000.0;
        String result=String.format(java.util.Locale.ROOT,"{\"environment\":\"jCardSim 3.0.5.11 / JDK %s\",\"iterations\":1024,\"samples\":10,\"verifyPinMeanMs\":%.3f,\"hardwareCalibrated\":false}%n",System.getProperty("java.version"),millis);
        Files.write(Paths.get("target/phase1-metrics.json"),result.getBytes(StandardCharsets.UTF_8));System.out.print(result);
    }
}
