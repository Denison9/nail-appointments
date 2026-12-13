package io.github.denison9.nailappointments.client;

public record ClientResponse(Long id, String fullName, String phone) {

    public static  ClientResponse from(Client client){
        return new ClientResponse(
                client.getId(),
                client.getFullName(),
                client.getPhone()
        );
    }

}
