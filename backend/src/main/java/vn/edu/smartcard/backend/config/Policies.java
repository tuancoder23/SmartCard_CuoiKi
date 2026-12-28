package vn.edu.smartcard.backend.config;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import java.math.BigDecimal;
@Service
public class Policies {
    private final JdbcTemplate jdbc;
    public Policies(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public int number(String key){int n=Integer.parseInt(value(key));if(n<1)throw new IllegalStateException("Invalid positive policy");return n;}
    public BigDecimal money(String key){var n=new BigDecimal(value(key));if(n.signum()<0)throw new IllegalStateException("Invalid money policy");return n;}
    public String value(String key){return jdbc.queryForObject("SELECT setting_value FROM system_settings WHERE setting_key=?",String.class,key);}
}
