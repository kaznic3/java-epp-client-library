package kz.newt.eppclient.web.session;

import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import kz.newt.rdap.DomainLookupResult;
import kz.newt.rdap.PublicDomainLookup;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Public HTTPS lookups independent of the EPP worker, account and connection lifecycle. */
@Service
public final class PublicLookupService {
    private final PublicDomainLookup lookup;
    private final Semaphore slots = new Semaphore(8);
    private final ExecutorService worker = Executors.newVirtualThreadPerTaskExecutor();

    @org.springframework.beans.factory.annotation.Autowired
    public PublicLookupService(
            @Value("${app.publicRdapBaseUrl:https://rdap.nic.kz/}") String baseUrl) {
        this(new PublicDomainLookup(URI.create(baseUrl), Duration.ofSeconds(15)));
    }

    PublicLookupService(PublicDomainLookup lookup) {
        this.lookup = lookup;
    }

    public CompletableFuture<DomainLookupResult> lookup(String name) {
        if (!slots.tryAcquire())
            return CompletableFuture.failedFuture(
                    new RejectedExecutionException("Сервис поиска занят обработкой запросов"));
        try {
            return CompletableFuture.supplyAsync(
                    () -> {
                        try {
                            return lookup.lookup(name);
                        } finally {
                            slots.release();
                        }
                    },
                    worker);
        } catch (RejectedExecutionException exception) {
            slots.release();
            return CompletableFuture.failedFuture(exception);
        }
    }

    @PreDestroy
    public void close() {
        worker.shutdownNow();
    }
}
