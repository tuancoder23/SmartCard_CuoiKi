package vn.edu.smartcard.backend.violation;
import java.time.*;
/** Any positive fraction of a 24-hour overdue period counts as the next day. */
public final class CompensationCalculator {
    private CompensationCalculator(){}
    public static long overdueDays(Instant due,Instant physicalReceipt){
        if(!physicalReceipt.isAfter(due))return 0;
        Duration elapsed=Duration.between(due,physicalReceipt);long days=elapsed.toDays();
        return elapsed.minusDays(days).isZero()?days:days+1;
    }
}
