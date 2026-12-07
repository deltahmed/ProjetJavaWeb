package com.example.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/clients")
public class ClientController {

    // Section 8 du TP : service lent.
    // Lancer avec  --client.delay-ms=10000  (ou CLIENT_DELAY_MS=10000) pour simuler la lenteur
    // sans modifier le code. Par defaut : 0 (service rapide).
    @Value("${client.delay-ms:0}")
    private long delayMs;

    @GetMapping("/{id}")
    public Client getClient(@PathVariable Long id) throws InterruptedException {
        if (delayMs > 0) {
            Thread.sleep(delayMs);
        }
        return new Client(id, "Alice");
    }
}
