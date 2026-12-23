package io.github.denison9.nailappointments.client;

import io.github.denison9.nailappointments.exception.NotFoundException;
import io.github.denison9.nailappointments.shop.Shop;
import io.github.denison9.nailappointments.shop.ShopRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClientService {

    private final ClientRepository clientRepository;
    private final ShopRepository shopRepository;


    public ClientService(ClientRepository clientRepository, ShopRepository shopRepository) {
        this.clientRepository = clientRepository;
        this.shopRepository = shopRepository;
    }

    public Client create(CreateClientRequest request, Long shopId){
        Shop shop = shopRepository.findById(shopId)
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε"));
        Client client = new Client(shop, request.fullName().trim(), request.phone().trim());
        return clientRepository.save(client);
    }

    @Transactional
    public Client update(Long id, UpdateClientRequest request, Long shopId){
        Client client = clientRepository.findByIdAndShopId(id, shopId)
                .orElseThrow(() -> new NotFoundException("Δεν βρέθηκε"));
        client.setFullName(request.fullName().trim());
        client.setPhone(request.phone().trim());
        return client;
    }

    public List<Client> search(Long shopId, String q){
        if (q.isBlank()){
            return List.of();
        }
        return clientRepository.search(shopId,q.trim());
    }

}
