package ru.xorxrx.bankingapi.service;


import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.xorxrx.bankingapi.entity.*;
import ru.xorxrx.bankingapi.exception.AccountNotFoundException;
import ru.xorxrx.bankingapi.exception.InvalidTransferException;
import ru.xorxrx.bankingapi.exception.UserNotFoundException;
import ru.xorxrx.bankingapi.repository.AccountRepository;
import ru.xorxrx.bankingapi.repository.TransactionRepository;
import ru.xorxrx.bankingapi.repository.UserRepository;


import java.math.BigDecimal;
import java.security.SecureRandom;

@Service
public class AccountService {
    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    public AccountService(AccountRepository accountRepository, UserRepository userRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public Account createAccount(Currency currency, Long userId) {
        User owner = userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
        Account account = new Account(currency, owner);
        account.setAccountNumber(generateAccountNumber());
        return accountRepository.save(account);
    }


    public void deleteAccount(Long id) {
        accountRepository.deleteById(id);
    }

    private String generateAccountNumber() {
        String number;

        do {
            StringBuilder sb = new StringBuilder(20);
            for (int i = 0; i < 20; i++) {
                sb.append(RANDOM.nextInt(10));
            }
            number = sb.toString();
        } while (accountRepository.existsByAccountNumber(number));
        return number;
    }

    private boolean isAdmin(User user) {
        return user.getRole() == UserRole.ADMIN;
    }

    public void checkAccess(Account account, User currentUser) {
        if (!isAdmin(currentUser) && !account.getOwner().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Not your account");
        }
    }

    public Page<Account> getAccounts(User currentUser, Pageable pageable) {
        return isAdmin(currentUser)
                ? accountRepository.findAll(pageable)
                : accountRepository.findByOwnerId(currentUser.getId(), pageable);
    }

    public Account getAccount(Long id, User currentUser) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new AccountNotFoundException(id));
        checkAccess(account, currentUser);
        return account;
    }

    @Transactional
    public void closeAccount(Long id, User currentUser) {
        Account account = accountRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new AccountNotFoundException(id));
        checkAccess(account, currentUser);

        if (account.getBalance().compareTo(BigDecimal.ZERO) != 0) {
            throw new InvalidTransferException("Balance must be zero to close the account");
        }
        account.setStatus(AccountStatus.CLOSED);
    }

    @Transactional
    public Transaction deposit(Long accountId, User currentUser, BigDecimal amount) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        checkAccess(account, currentUser);
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransferException("Account is not active");
        }
        account.setBalance(account.getBalance().add(amount));

        Transaction t = new Transaction();
        t.setAmount(amount);
        t.setType(TransactionType.DEPOSIT);
        t.setStatus(TransactionStatus.SUCCESS);
        t.setReceiverAccount(account);
        return transactionRepository.save(t);
    }

}
