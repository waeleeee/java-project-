package service;

import entity.User;
import entity.Intervention;
import enums.RoleName;
import java.util.List;
import java.util.regex.Pattern;
import repository.LoginAttemptRepository;
import repository.InterventionRepository;
import repository.UserRepository;
import security.LoginAttemptPolicy;
import security.SecurityService;
import util.Db;
import util.NotFoundException;

public class UserService {
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,50}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private final UserRepository users = new UserRepository();
    private final InterventionRepository interventions = new InterventionRepository();
    private final LoginAttemptRepository loginAttempts = new LoginAttemptRepository();

    /** Returns the user when credentials are valid and the account is enabled, otherwise null. */
    public User authenticate(String username, String password, String remoteAddress) {
        if (username == null || password == null) {
            return null;
        }
        String usernameKey = LoginAttemptPolicy.usernameKey(username);
        if (Db.read(() -> loginAttempts.isLocked(usernameKey, remoteAddress))) {
            return null;
        }
        User user = Db.read(() -> users.findByUsername(username.trim()));
        if (user != null && user.isEnabled() && SecurityService.verifyPassword(password, user.getPassword())) {
            Db.tx(() -> loginAttempts.clear(usernameKey, remoteAddress));
            return user;
        }
        Db.tx(() -> loginAttempts.recordFailure(usernameKey, remoteAddress));
        return null;
    }

    /** Self-service change: the current password is checked with the same lockout as the sign-in page. */
    public User changePassword(Long userId, String current, String replacement, String confirmation,
                               String remoteAddress) {
        User user = get(userId);
        validatePassword(replacement);
        if (!replacement.equals(confirmation)) {
            throw new IllegalArgumentException("The new password and its confirmation do not match");
        }
        if (replacement.equals(current)) {
            throw new IllegalArgumentException("Choose a password that is different from the current one");
        }
        if (authenticate(user.getUsername(), current, remoteAddress) == null) {
            throw new IllegalArgumentException("The current password is incorrect");
        }
        return Db.tx(() -> {
            User managed = users.findById(userId);
            managed.setPassword(SecurityService.hashPassword(replacement));
            return managed;
        });
    }

    public User findAuthenticationUser(Long id) {
        return Db.read(() -> users.findById(id));
    }

    public User get(Long id) {
        User u = Db.read(() -> users.findById(id));
        if (u == null) {
            throw new NotFoundException("User not found");
        }
        return u;
    }

    public List<User> search(String q, RoleName role) {
        return Db.read(() -> users.search(q, role));
    }

    public List<User> technicians() {
        return Db.read(() -> users.findByRole(RoleName.TECHNICIAN));
    }

    private static void validate(String username, String email, String firstName, String lastName, RoleName role) {
        if (username == null || !USERNAME.matcher(username.trim()).matches()) {
            throw new IllegalArgumentException("Username must be 3-50 characters (letters, digits, . _ -)");
        }
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("A valid email is required");
        }
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("First name and last name are required");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role is required");
        }
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 8 || !password.matches(".*[A-Za-z].*") || !password.matches(".*\\d.*")) {
            throw new IllegalArgumentException("Password must be at least 8 characters with letters and digits");
        }
    }

    public User create(String username, String email, String password, String firstName, String lastName,
                       RoleName role, String specialty, boolean available) {
        validate(username, email, firstName, lastName, role);
        validatePassword(password);
        return Db.tx(() -> {
            if (users.findByUsername(username.trim()) != null) {
                throw new IllegalArgumentException("Username already exists");
            }
            if (users.findByEmail(email.trim()) != null) {
                throw new IllegalArgumentException("Email already exists");
            }
            User u = new User(username.trim(), email.trim(), SecurityService.hashPassword(password),
                    firstName.trim(), lastName.trim(), role);
            u.setSpecialty(blankToNull(specialty));
            u.setAvailable(available);
            return users.save(u);
        });
    }

    public User update(Long id, String username, String email, String newPassword, String firstName, String lastName,
                       RoleName role, String specialty, boolean available, Long actingUserId) {
        validate(username, email, firstName, lastName, role);
        if (newPassword != null && !newPassword.isEmpty()) {
            validatePassword(newPassword);
        }
        return Db.tx(() -> {
            User u = users.findById(id);
            if (u == null) {
                throw new NotFoundException("User not found");
            }
            User byName = users.findByUsername(username.trim());
            if (byName != null && !byName.getId().equals(id)) {
                throw new IllegalArgumentException("Username already exists");
            }
            User byMail = users.findByEmail(email.trim());
            if (byMail != null && !byMail.getId().equals(id)) {
                throw new IllegalArgumentException("Email already exists");
            }
            if (id.equals(actingUserId) && role != u.getRole()) {
                throw new IllegalArgumentException("You cannot change your own role");
            }
            if (role != u.getRole()) {
                requireNoActiveInterventions(interventions.findActiveForTechnician(id));
            }
            u.setUsername(username.trim());
            u.setEmail(email.trim());
            u.setFirstName(firstName.trim());
            u.setLastName(lastName.trim());
            u.setRole(role);
            u.setSpecialty(blankToNull(specialty));
            u.setAvailable(available);
            if (newPassword != null && !newPassword.isEmpty()) {
                u.setPassword(SecurityService.hashPassword(newPassword));
            }
            return u;
        });
    }

    public User setEnabled(Long id, boolean enabled, Long actingUserId) {
        return Db.tx(() -> {
            User u = users.findById(id);
            if (u == null) {
                throw new NotFoundException("User not found");
            }
            if (id.equals(actingUserId) && !enabled) {
                throw new IllegalArgumentException("You cannot deactivate your own account");
            }
            if (!enabled) {
                requireNoActiveInterventions(interventions.findActiveForTechnician(id));
            }
            u.setEnabled(enabled);
            return u;
        });
    }

    static void requireNoActiveInterventions(List<Intervention> activeInterventions) {
        if (activeInterventions.isEmpty()) {
            return;
        }
        String assignments = activeInterventions.stream()
                .map(i -> "#" + i.getId() + " \"" + i.getMaintenanceRequest().getTitle() + "\" (" + i.getStatus() + ")")
                .collect(java.util.stream.Collectors.joining(", "));
        throw new IllegalArgumentException("Reassign these active interventions before changing this user's role "
                + "or deactivating the account: " + assignments);
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
