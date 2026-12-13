package io.github.denison9.nailappointments.client;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/clients")
public class ClientController {

    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse create(@Valid @RequestBody CreateClientRequest request,
                                @AuthenticationPrincipal Jwt jwt){
        Long shopId = jwt.getClaim("shopId");
        return ClientResponse.from(clientService.create(request,shopId));
    }

    @GetMapping
    public List<ClientResponse> search(@RequestParam String q,
                                       @AuthenticationPrincipal Jwt jwt){
        Long shopId = jwt.getClaim("shopId");
        return clientService.search(shopId,q).stream().map(ClientResponse::from).toList();
    }
    
}
