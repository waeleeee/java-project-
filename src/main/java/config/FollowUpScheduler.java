package config;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import service.OutcomeService;

/** Asks requesters whether a repair lasted once its observation period is over. */
@WebListener
public class FollowUpScheduler implements ServletContextListener {
    private static final Logger LOGGER = Logger.getLogger(FollowUpScheduler.class.getName());
    private ScheduledExecutorService executor;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "maintenix-repair-follow-up");
            thread.setDaemon(true);
            return thread;
        });
        executor.scheduleWithFixedDelay(() -> {
            try {
                new OutcomeService().sendFollowUps(LocalDateTime.now());
            } catch (RuntimeException e) {
                LOGGER.log(Level.SEVERE, "Unable to send repair follow-ups", e);
            }
        }, 1, 60, TimeUnit.MINUTES);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
