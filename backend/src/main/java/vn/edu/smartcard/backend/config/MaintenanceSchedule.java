package vn.edu.smartcard.backend.config;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
@Component @ConditionalOnProperty(name="app.scheduler-enabled",havingValue="true",matchIfMissing=true)
public class MaintenanceSchedule {
    private final WorkflowMaintenance service;public MaintenanceSchedule(WorkflowMaintenance service){this.service=service;}
    @Scheduled(fixedDelayString="${MAINTENANCE_INTERVAL_MS:60000}") public void expire(){service.expire();}
}
