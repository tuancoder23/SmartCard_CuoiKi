package vn.edu.smartcard.backend;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest
class MySqlContextTest {
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",()->"jdbc:mysql://127.0.0.1:8081/smartcard_equipment_management_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true");
        r.add("spring.datasource.username",()->System.getenv("DB_USERNAME"));r.add("spring.datasource.password",()->System.getenv("DB_PASSWORD"));r.add("app.scheduler-enabled",()->false);
    }
    @Autowired JdbcTemplate jdbc;
    @Test void flywayCreatesSchemaAndHibernateValidatesOnActualMySql8(){assertTrue(jdbc.queryForObject("SELECT VERSION()",String.class).startsWith("8."));assertEquals(6,jdbc.queryForObject("SELECT COUNT(*) FROM flyway_schema_history WHERE success=1",Integer.class));assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='card_agent_jobs' AND column_name='admin_session_id'",Integer.class));}
}
