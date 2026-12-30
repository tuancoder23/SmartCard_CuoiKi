package vn.edu.smartcard.student.config;
import java.net.URI;
import java.time.Duration;
import vn.edu.smartcard.student.model.StudentFailure;

public record StudentConfig(URI apiBase,Duration httpTimeout,Duration monitorInterval,Duration pollingInterval){
    public StudentConfig{
        if(apiBase==null || apiBase.getHost()==null || apiBase.getUserInfo()!=null || apiBase.getFragment()!=null || apiBase.getQuery()!=null)throw new IllegalArgumentException("Invalid API configuration");
        boolean local="127.0.0.1".equals(apiBase.getHost())||"localhost".equals(apiBase.getHost());
        if(!"https".equals(apiBase.getScheme()) && !(local&&"http".equals(apiBase.getScheme())))throw new IllegalArgumentException("HTTPS required except explicit loopback HTTP");
        if(httpTimeout.toSeconds()<1||httpTimeout.toSeconds()>60||monitorInterval.toMillis()<100||pollingInterval.toSeconds()<2)throw new IllegalArgumentException("Invalid timeout configuration");
    }
    public static StudentConfig environment(){String url=System.getenv().getOrDefault("SMARTCARD_API_URL","http://127.0.0.1:8080/api/v1");return new StudentConfig(URI.create(url.replaceAll("/+$", "")),Duration.ofSeconds(number("SMARTCARD_HTTP_TIMEOUT_SECONDS",15)),Duration.ofMillis(number("SMARTCARD_MONITOR_MILLIS",250)),Duration.ofSeconds(number("SMARTCARD_POLL_SECONDS",10)));}
    private static long number(String key,long fallback){try{return Long.parseLong(System.getenv().getOrDefault(key,Long.toString(fallback)));}catch(NumberFormatException e){throw new IllegalArgumentException("Invalid non-secret application configuration");}}
}
