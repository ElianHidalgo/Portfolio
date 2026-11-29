package dev.elianhidalgo.portfolio.contact.application;

import dev.elianhidalgo.portfolio.contact.domain.ContactMessage;
import dev.elianhidalgo.portfolio.contact.domain.ContactMessageRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContactService {

    /** Advisory lock key that serializes the daily-cap check across concurrent submits. */
    public static final long DAILY_CAP_LOCK_KEY = 8_100_001L;

    private final ContactMessageRepository messages;
    private final int dailyCap;

    public ContactService(ContactMessageRepository messages, @Value("${app.contact.daily-cap:50}") int dailyCap) {
        this.messages = messages;
        this.dailyCap = dailyCap;
    }

    /**
     * Stores the message unless the last 24 hours already reached the cap. The advisory lock
     * makes count-then-insert atomic: parallel submits wait their turn instead of all seeing
     * the same count. A wait longer than the lock timeout fails with a
     * {@link org.springframework.dao.CannotAcquireLockException}.
     */
    @Transactional
    public void submit(NewContactMessage message) {
        messages.setLockTimeout();
        messages.lockDailyCap(DAILY_CAP_LOCK_KEY);
        if (messages.countLast24Hours() >= dailyCap) {
            throw new InboxFullException();
        }
        messages.save(new ContactMessage(message.name(), message.email(), message.body(), message.locale()));
    }
}
