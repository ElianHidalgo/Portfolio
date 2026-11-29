package dev.elianhidalgo.portfolio.contact;

import static org.assertj.core.api.Assertions.assertThat;

import dev.elianhidalgo.portfolio.TestcontainersConfiguration;
import dev.elianhidalgo.portfolio.contact.application.ContactService;
import dev.elianhidalgo.portfolio.contact.application.InboxFullException;
import dev.elianhidalgo.portfolio.contact.application.NewContactMessage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ContactServiceConcurrencyTests {

    private static final int SENDERS = 10;

    @Autowired
    ContactService contact;

    @Autowired
    PostgreSQLContainer postgres;

    @Value("${app.contact.daily-cap:50}")
    int dailyCap;

    private SingleConnectionDataSource ownerConnection;
    private JdbcTemplate owner;

    @BeforeEach
    void fillInboxToTwoBelowTheCap() {
        ownerConnection = new SingleConnectionDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword(), true);
        owner = new JdbcTemplate(ownerConnection);
        owner.update("delete from contact.message");
        owner.update("""
                insert into contact.message (name, email, body, locale)
                select 'Seed', 'seed@example.com', 'A message already in the inbox.', 'en'
                from generate_series(1, ?)""", dailyCap - 2);
    }

    @AfterEach
    void emptyInbox() {
        owner.update("delete from contact.message");
        ownerConnection.destroy();
    }

    @RepeatedTest(5)
    void parallelSubmitsNeverPassTheDailyCap() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger rejections = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(SENDERS);
        try {
            List<Future<?>> sends = new ArrayList<>();
            for (int i = 0; i < SENDERS; i++) {
                sends.add(pool.submit(() -> {
                    assertThat(start.await(10, TimeUnit.SECONDS)).isTrue();
                    try {
                        contact.submit(new NewContactMessage(
                                "Ana", "ana@example.com", "Hello, I have a project.", "es"));
                    } catch (InboxFullException rejected) {
                        rejections.incrementAndGet();
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> send : sends) {
                send.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }

        Integer stored = owner.queryForObject("select count(*) from contact.message", Integer.class);
        assertThat(stored).isEqualTo(dailyCap);
        assertThat(rejections).hasValue(SENDERS - 2);
    }
}
