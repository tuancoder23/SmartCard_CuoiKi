package vn.edu.smartcard.backend.card;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.*;
import java.time.format.DateTimeFormatter;
import vn.edu.smartcard.backend.common.DomainError;
@Service
public class CardSequenceService {
    private final JdbcTemplate jdbc;private final Clock clock;
    public CardSequenceService(JdbcTemplate jdbc,Clock clock){this.jdbc=jdbc;this.clock=clock;}
    @Transactional(propagation=Propagation.REQUIRES_NEW) public String next(){
        LocalDate date=LocalDate.now(clock.withZone(ZoneId.of("Asia/Ho_Chi_Minh")));
        jdbc.update("INSERT INTO card_daily_sequences(sequence_date,last_sequence,updated_at) VALUES (?,LAST_INSERT_ID(1),UTC_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE last_sequence=LAST_INSERT_ID(last_sequence+1),updated_at=UTC_TIMESTAMP(6)",date);
        Long n=jdbc.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
        if(n==null || n>999999)throw new DomainError("CARD_DAILY_LIMIT_REACHED",409);
        return "SC-"+date.format(DateTimeFormatter.BASIC_ISO_DATE)+"-"+String.format(java.util.Locale.ROOT,"%06d",n);
    }
}
