package ru.xorxrx.bankingapi.service;

import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import ru.xorxrx.bankingapi.dto.request.TransferRequest;
import ru.xorxrx.bankingapi.entity.*;
import ru.xorxrx.bankingapi.exception.AccountNotFoundException;
import ru.xorxrx.bankingapi.exception.InsufficientFundsException;
import ru.xorxrx.bankingapi.exception.InvalidTransferException;
import ru.xorxrx.bankingapi.repository.AccountRepository;
import ru.xorxrx.bankingapi.repository.TransactionRepository;

import org.springframework.security.access.AccessDeniedException;

@Service
public class TransferService {
    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    public TransferService(AccountRepository accountRepository, TransactionRepository transactionRepository) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
    }

    @Transactional
    public Transaction transfer(Long currentUserId, TransferRequest request) {
        Long senderId = request.senderAccountId();
        Long receiverId = request.receiverAccountId();

        if (senderId.equals(receiverId)) {
            throw new InvalidTransferException("Cannot transfer to same account");
        }

        Long firstId = Math.min(senderId, receiverId);
        Long secondId = Math.max(senderId, receiverId);

        Account first = accountRepository.findByIdForUpdate(firstId)
                .orElseThrow(() -> new AccountNotFoundException(firstId));
        Account second = accountRepository.findByIdForUpdate(secondId)
                .orElseThrow(() -> new AccountNotFoundException(secondId));

        Account sender = senderId.equals(firstId) ? first : second;
        Account receiver = senderId.equals(firstId) ? second : first;

        if (!sender.getOwner().getId().equals(currentUserId)) {
            throw new AccessDeniedException("Not your account");
        }
        if (sender.getStatus() != AccountStatus.ACTIVE || receiver.getStatus() != AccountStatus.ACTIVE) {
            throw new InvalidTransferException("Both accounts must be active");
        }
        if (sender.getCurrency() != receiver.getCurrency()) {
            throw new InvalidTransferException("Currencies do not match");
        }
        if (sender.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException();
        }

        sender.setBalance(sender.getBalance().subtract(request.amount()));
        receiver.setBalance(receiver.getBalance().add(request.amount()));

        Transaction t = new Transaction();
        t.setAmount(request.amount());
        t.setType(TransactionType.TRANSFER);
        t.setStatus(TransactionStatus.SUCCESS);
        t.setSenderAccount(sender);
        t.setReceiverAccount(receiver);
        return transactionRepository.save(t);
    }
}
