package config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.time.LocalDate;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import service.PreventiveMaintenanceService;

@WebListener
public class PreventiveMaintenanceScheduler implements ServletContextListener {
    private static final Logger LOGGER = Logger.getLogger(PreventiveMaintenanceScheduler.class.getName());
    private ScheduledExecutorService executor;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "maintenix-preventive-maintenance");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(() -> {
            try {
                new PreventiveMaintenanceService().createDueRequests(LocalDate.now());
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, "Unable to generate due preventive maintenance requests", e);
            }
        }, 1, 15, TimeUnit.MINUTES);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
