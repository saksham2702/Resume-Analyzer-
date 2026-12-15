import java.util.Locale;
import java.util.UUID;

public final class User {
    private final String id;
    private String name;
    private final String email;

    public User(String name, String email) {
        this(UUID.randomUUID().toString(), name, email);
    }

    public User(String id, String name, String email) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("User ID cannot be empty.");
        }
        this.id = id.trim();
        setName(name);
        if (email == null || email.trim().isEmpty()
                || !email.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                || email.trim().length() > 254) {
            throw new IllegalArgumentException("Enter a valid email address.");
        }
        this.email = email.trim().toLowerCase(Locale.ROOT);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Name cannot be empty.");
        }
        this.name = name.trim();
    }

    public String getEmail() {
        return email;
    }
}
