package ru.xorxrx.bankingapi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import ru.xorxrx.bankingapi.dto.request.TransferRequest;
import ru.xorxrx.bankingapi.entity.Account;
import ru.xorxrx.bankingapi.entity.Currency;
import ru.xorxrx.bankingapi.entity.User;
import ru.xorxrx.bankingapi.exception.InsufficientFundsException;
import ru.xorxrx.bankingapi.repository.AccountRepository;
import ru.xorxrx.bankingapi.repository.UserRepository;
import ru.xorxrx.bankingapi.service.TransferService;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "JWT_SECRET=dGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtdGVzdC1zZWNyZXQtMTIzNDU2"
})

public class TransferConcurrencyTest {

    @Autowired
    TransferService transferService;
    @Autowired
    UserRepository userRepository;
    @Autowired
    AccountRepository accountRepository;

    private User owner;
    private Account a;
    private Account b;

    @BeforeEach
    void setUp() {
        String email = "test-" + UUID.randomUUID() + "@mail.com";
        owner = userRepository.save(new User("Test User", "hash", email));
        a = new Account(Currency.USD, owner);      // подставьте своё значение enum
        a.setAccountNumber(UUID.randomUUID().toString().substring(0, 20));
        a.setBalance(new BigDecimal("500.00"));
        a = accountRepository.save(a);

        b = new Account(Currency.USD, owner);
        b.setAccountNumber(UUID.randomUUID().toString().substring(0, 20));
        b = accountRepository.save(b);
    }


    @Test
    void parallelTransfersNeverOverdraw() throws Exception {
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();

        TransferRequest request = new TransferRequest(a.getId(), b.getId(), new BigDecimal("100.0"));

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    transferService.transfer(owner.getId(), request);
                    ok.incrementAndGet();
                } catch (InsufficientFundsException e) {
                    insufficient.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }
        ready.await();
        start.countDown();

        for (Future<?> f : futures) f.get();
        pool.shutdown();


        BigDecimal balA = accountRepository.findById(a.getId()).orElseThrow().getBalance();
        BigDecimal balB = accountRepository.findById(b.getId()).orElseThrow().getBalance();

        assertThat(ok.get()).isEqualTo(5);
        assertThat(insufficient.get()).isEqualTo(5);
        assertThat(balA).isEqualByComparingTo("0");
        assertThat(balB).isEqualByComparingTo("500");
    }

    // в AccountRepository блокируем счет с минимальным id, поэтому не случается что A держит 1 и ждёт 2. B держит 2 и ждёт 1(DEADLOCK).
    // Получается A блокирует счёт 1 (меньший) B хочет счёт 1 (тоже меньший), ждёт
    // A блокирует счёт 2 B ничего не держит, просто стоит в очереди
    // A делает перевод, commit, снимает 1 и 2
    // B получает 1, потом 2, делает перевод
    @Test
    void parallelTransfersNeverBlock() throws Exception {
        a.setBalance(new BigDecimal("500.00"));
        b.setBalance(new BigDecimal("500.00"));
        a = accountRepository.save(a);
        b = accountRepository.save(b);

        int threads = 100;
        BigDecimal sumBalances = new BigDecimal(1000);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();

        TransferRequest requestAB = new TransferRequest(a.getId(), b.getId(), new BigDecimal("10.0"));
        TransferRequest requestBA = new TransferRequest(b.getId(), a.getId(), new BigDecimal("10.0"));


        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            int finalI = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    if (finalI % 2 == 0) {
                        transferService.transfer(owner.getId(), requestAB);
                        ok.incrementAndGet();
                    } else {
                        transferService.transfer(owner.getId(), requestBA);
                        ok.incrementAndGet();
                    }

                } catch (InsufficientFundsException e) {
                    insufficient.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }));
        }
        ready.await();
        start.countDown();
        for (Future<?> f : futures) f.get();
        pool.shutdown();

        BigDecimal balA = accountRepository.findById(a.getId()).orElseThrow().getBalance();
        BigDecimal balB = accountRepository.findById(b.getId()).orElseThrow().getBalance();

        assertThat(balB.add(balA)).isEqualByComparingTo(sumBalances);
        assertThat(insufficient.get()).isEqualTo(0);
        assertThat(ok.get()).isEqualTo(threads);
    }
}
