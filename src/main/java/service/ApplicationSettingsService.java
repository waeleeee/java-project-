package service;

import entity.ApplicationSetting;
import enums.Priority;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import repository.ApplicationSettingRepository;
import util.Db;

public class ApplicationSettingsService {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private final ApplicationSettingRepository settings = new ApplicationSettingRepository();

    public Map<String, String> current() {
        return Db.read(() -> {
            Map<String, String> result = new LinkedHashMap<>();
            result.put("organizationName", "MAINTENIX");
            result.put("supportEmail", "");
            result.put("defaultPriority", Priority.MEDIUM.name());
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
                        break;
                }
            }
            return result;
        });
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
        Db.tx(() -> {
            save("organization_name", name);
            save("support_email", email);
            save("default_priority", defaultPriority.name());
        });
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
