package dev.elianhidalgo.portfolio.contact.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

/** A message a visitor sent from the public contact form. */
@Entity
@Table(schema = "contact", name = "message")
public class ContactMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String email;
    private String body;
    private String locale;

    /** Set by the database ({@code default now()}): the same clock the daily cap counts with. */
    @Generated(event = EventType.INSERT)
    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    private boolean read;

    protected ContactMessage() {}

    public ContactMessage(String name, String email, String body, String locale) {
        this.name = name;
        this.email = email;
        this.body = body;
        this.locale = locale;
    }

    public void markRead(boolean read) {
        this.read = read;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getBody() { return body; }
    public String getLocale() { return locale; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
}
