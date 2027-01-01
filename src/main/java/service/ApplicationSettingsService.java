package service;

import entity.ApplicationSetting;
import enums.Priority;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import repository.ApplicationSettingRepository;
import repository.MaintenanceRequestRepository;
import util.Db;

public class ApplicationSettingsService {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private final ApplicationSettingRepository settings = new ApplicationSettingRepository();
    private final MaintenanceRequestRepository requests = new MaintenanceRequestRepository();

    public Map<String, String> current() {
        return Db.read(() -> {
            Map<String, String> result = new LinkedHashMap<>();
            result.put("organizationName", "MAINTENIX");
            result.put("supportEmail", "");
            result.put("defaultPriority", Priority.MEDIUM.name());
            for (Priority priority : Priority.values()) {
                result.put(slaSettingName(priority), Integer.toString(SlaPolicy.defaultHours(priority)));
            }
            for (ApplicationSetting setting : settings.findAll()) {
                switch (setting.getKey()) {
                    case "organization_name":
                        result.put("organizationName", setting.getValue());
                        break;
                    case "support_email":
                        result.put("supportEmail", setting.getValue());
                        break;
                    case "default_priority":
                        result.put("defaultPriority", setting.getValue());
                        break;
                    default:
                        for (Priority priority : Priority.values()) {
                            if (setting.getKey().equals(slaSettingKey(priority))) {
                                result.put(slaSettingName(priority), setting.getValue());
                            }
                        }
                        break;
                }
            }
            return result;
        });
    }

    /** Tunable choices of the knowledge model, or their defaults. */
    public KnowledgeSettings knowledge() {
        return Db.read(() -> new KnowledgeSettings(
                number("knowledge_minimum_cases", KnowledgeSettings.DEFAULTS.minimumCases()),
                number("knowledge_expert_support_percent", KnowledgeSettings.DEFAULTS.expertSupportPercent()),
                number("knowledge_half_life_months", KnowledgeSettings.DEFAULTS.halfLifeMonths())));
    }

    public void updateKnowledge(KnowledgeSettings model) {
        Db.tx(() -> {
            save("knowledge_minimum_cases", Integer.toString(model.minimumCases()));
            save("knowledge_expert_support_percent", Integer.toString(model.expertSupportPercent()));
            save("knowledge_half_life_months", Integer.toString(model.halfLifeMonths()));
        });
    }

    private int number(String key, int defaultValue) {
        ApplicationSetting setting = settings.findByKey(key);
        return setting == null ? defaultValue : Integer.parseInt(setting.getValue());
    }

    public Priority defaultPriority() {
        String value = current().get("defaultPriority");
        try {
            return Priority.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("Stored default request priority is invalid", e);
        }
    }

    public void update(String organizationName, String supportEmail, Priority defaultPriority) {
        update(organizationName, supportEmail, defaultPriority,
                SlaPolicy.defaultHours(Priority.CRITICAL), SlaPolicy.defaultHours(Priority.HIGH),
                SlaPolicy.defaultHours(Priority.MEDIUM), SlaPolicy.defaultHours(Priority.LOW));
    }

    public void update(String organizationName, String supportEmail, Priority defaultPriority,
                       int criticalHours, int highHours, int mediumHours, int lowHours) {
        String name = organizationName == null ? "" : organizationName.trim();
        String email = supportEmail == null ? "" : supportEmail.trim();
        if (name.isEmpty() || name.length() > 100) {
            throw new IllegalArgumentException("Organization name is required (1-100 characters)");
        }
        if (!email.isEmpty() && (email.length() > 100 || !EMAIL.matcher(email).matches())) {
            throw new IllegalArgumentException("Enter a valid support email address");
        }
        if (defaultPriority == null) {
            throw new IllegalArgumentException("Default request priority is required");
        }
        Map<Priority, Integer> slaHours = new EnumMap<>(Priority.class);
        slaHours.put(Priority.CRITICAL, criticalHours);
        slaHours.put(Priority.HIGH, highHours);
        slaHours.put(Priority.MEDIUM, mediumHours);
        slaHours.put(Priority.LOW, lowHours);
        slaHours.values().forEach(hours -> SlaPolicy.dueAt(LocalDateTime.now(), hours));
        Db.tx(() -> {
            save("organization_name", name);
            save("support_email", email);
            save("default_priority", defaultPriority.name());
            for (Map.Entry<Priority, Integer> entry : slaHours.entrySet()) {
                save(slaSettingKey(entry.getKey()), Integer.toString(entry.getValue()));
            }
            requests.recalculateSlaDueDates(slaHours);
        });
    }

    public int slaHours(Priority priority) {
        if (priority == null) {
            throw new IllegalArgumentException("Priority is required");
        }
        String value = current().get(slaSettingName(priority));
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Stored SLA setting is invalid for " + priority, e);
        }
    }

    public LocalDateTime dueAt(LocalDateTime createdAt, Priority priority) {
        if (createdAt == null || priority == null) {
            throw new IllegalArgumentException("Request creation time and priority are required");
        }
        return SlaPolicy.dueAt(createdAt, slaHours(priority));
    }

    private static String slaSettingName(Priority priority) {
        return "sla" + priority.name().charAt(0) + priority.name().substring(1).toLowerCase() + "Hours";
    }

    private static String slaSettingKey(Priority priority) {
        return "sla_hours_" + priority.name().toLowerCase();
    }

    private void save(String key, String value) {
        ApplicationSetting setting = settings.findByKey(key);
        if (setting == null) {
            settings.save(new ApplicationSetting(key, value));
        } else {
            setting.setValue(value);
        }
    }
}
