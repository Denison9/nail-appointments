package io.github.denison9.nailappointments.client;

import io.github.denison9.nailappointments.config.ApiErrors;
import io.swagger.v3.oas.annotations.Operation;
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
    @Operation(summary = "Νέα πελάτισσα")
    @ApiErrors(400)
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse create(@Valid @RequestBody CreateClientRequest request,
                                @AuthenticationPrincipal Jwt jwt){
        Long shopId = jwt.getClaim("shopId");
        return ClientResponse.from(clientService.create(request,shopId));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Διόρθωση στοιχείων πελάτισσας")
    @ApiErrors({400, 404})
    public ClientResponse update(@PathVariable Long id,
                                 @Valid @RequestBody UpdateClientRequest request,
                                 @AuthenticationPrincipal Jwt jwt){
        Long shopId = jwt.getClaim("shopId");
        return ClientResponse.from(clientService.update(id,request,shopId));
    }

    @GetMapping
    @Operation(summary = "Αναζήτηση πελάτισσας με όνομα ή τηλέφωνο")
    @ApiErrors(400)
    public List<ClientResponse> search(@RequestParam String q,
                                       @AuthenticationPrincipal Jwt jwt){
        Long shopId = jwt.getClaim("shopId");
        return clientService.search(shopId,q).stream().map(ClientResponse::from).toList();
    }
    
}
