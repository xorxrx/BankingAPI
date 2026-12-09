package ru.xorxrx.bankingapi.controller;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.xorxrx.bankingapi.dto.request.TransferRequest;
import ru.xorxrx.bankingapi.dto.response.TransferResponse;
import ru.xorxrx.bankingapi.entity.Transaction;
import ru.xorxrx.bankingapi.entity.User;
import ru.xorxrx.bankingapi.service.TransferService;

@RestController
@RequestMapping("/transfers")
public class TransferController {

    private final TransferService transferService;

    @Autowired
    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }


    @PostMapping
    public ResponseEntity<TransferResponse> transfer(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody TransferRequest request) {
        Transaction t = transferService.transfer(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(TransferResponse.from(t));
    }
}
