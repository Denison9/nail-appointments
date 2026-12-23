package io.github.denison9.nailappointments.client;

import io.github.denison9.nailappointments.security.TokenService;
import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Web tests για /api/clients. Seed: η Μαρία (μαγαζί μητέρας) και η Σοφία (μαγαζί φίλης).
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClientControllerTest {

    @Autowired
    MockMvc mockMvc;
    @Autowired
    TokenService tokenService;
    @Autowired
    TechnicianRepository technicianRepository;
    @Autowired
    ClientRepository clientRepository;

    Technician maria;
    Technician sofia;
    String mariaToken;

    @BeforeEach
    void setUp() {
        maria = technicianRepository.findByUsername("maria").orElseThrow();
        sofia = technicianRepository.findByUsername("sofia").orElseThrow();
        mariaToken = tokenService.createToken(maria);
    }

    private ResultActions postClient(String json) throws Exception {
        return mockMvc.perform(post("/api/clients")
                .header("Authorization", "Bearer " + mariaToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions putClient(Object id, String json) throws Exception {
        return mockMvc.perform(put("/api/clients/{id}", id)
                .header("Authorization", "Bearer " + mariaToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void create_returns201_andTrimsValues() throws Exception {
        postClient("""
                {"fullName": "  Νέα Πελάτισσα ", "phone": " 6911111111 "}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Νέα Πελάτισσα"))
                .andExpect(jsonPath("$.phone").value("6911111111"));
    }

    @Test
    void create_returns401_withoutToken() throws Exception {
        mockMvc.perform(post("/api/clients")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Χωρίς token", "phone": "6911111111"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void create_returns400_whenNameBlank() throws Exception {
        postClient("""
                {"fullName": "   ", "phone": "6911111111"}
                """)
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_returns400_whenNameTooLong() throws Exception {
        postClient("""
                {"fullName": "%s", "phone": "6911111111"}
                """.formatted("α".repeat(101)))
                .andExpect(status().isBadRequest());
    }

    // R18: η αναζήτηση βλέπει ΜΟΝΟ πελάτισσες του δικού μου μαγαζιού.
    @Test
    void search_returnsOnlyOwnShopClients() throws Exception {
        clientRepository.save(new Client(maria.getShop(), "Ζωζώ Μαμάς", "6922222222"));
        clientRepository.save(new Client(sofia.getShop(), "Ζωζώ Φίλης", "6933333333"));

        mockMvc.perform(get("/api/clients")
                        .param("q", "Ζωζώ")
                        .header("Authorization", "Bearer " + mariaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fullName").value("Ζωζώ Μαμάς"));
    }

    @Test
    void search_findsByPhone() throws Exception {
        clientRepository.save(new Client(maria.getShop(), "Τηλέφωνο Τεστ", "6944444444"));

        mockMvc.perform(get("/api/clients")
                        .param("q", "694444")
                        .header("Authorization", "Bearer " + mariaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Τηλέφωνο Τεστ"));
    }

    @Test
    void search_returnsEmpty_whenQueryBlank() throws Exception {
        mockMvc.perform(get("/api/clients")
                        .param("q", "   ")
                        .header("Authorization", "Bearer " + mariaToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void update_returns200_andSavesTrimmedValues() throws Exception {
        Long id = clientRepository.save(new Client(maria.getShop(), "Παλιό Όνομα", "6955555555")).getId();
        try {
            putClient(id, """
                    {"fullName": "  Νέο Όνομα ", "phone": " 6966666666 "}
                    """)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(id))
                    .andExpect(jsonPath("$.fullName").value("Νέο Όνομα"))
                    .andExpect(jsonPath("$.phone").value("6966666666"));

            Client saved = clientRepository.findById(id).orElseThrow();
            assertEquals("Νέο Όνομα", saved.getFullName());
            assertEquals("6966666666", saved.getPhone());
        } finally {
            clientRepository.deleteById(id);
        }
    }

    @Test
    void update_returns404_forOtherShop() throws Exception {
        Long id = clientRepository.save(new Client(sofia.getShop(), "Πελάτισσα Φίλης", "6977777777")).getId();

        putClient(id, """
                {"fullName": "Νέο Όνομα", "phone": "6966666666"}
                """)
                .andExpect(status().isNotFound());

        Client unchanged = clientRepository.findById(id).orElseThrow();
        assertEquals("Πελάτισσα Φίλης", unchanged.getFullName());
        assertEquals("6977777777", unchanged.getPhone());
    }

    @Test
    void update_returns404_whenClientMissing() throws Exception {
        putClient(999999999L, """
                {"fullName": "Νέο Όνομα", "phone": "6966666666"}
                """)
                .andExpect(status().isNotFound());
    }

    @Test
    void update_returns400_whenNameBlank() throws Exception {
        Client client = clientRepository.save(new Client(maria.getShop(), "Παλιό Όνομα", "6955555555"));

        putClient(client.getId(), """
                {"fullName": "   ", "phone": "6966666666"}
                """)
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_returns400_whenIdNotNumber() throws Exception {
        putClient("abc", """
                {"fullName": "Νέο Όνομα", "phone": "6966666666"}
                """)
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_returns401_withoutToken() throws Exception {
        Client client = clientRepository.save(new Client(maria.getShop(), "Παλιό Όνομα", "6955555555"));

        mockMvc.perform(put("/api/clients/{id}", client.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName": "Νέο Όνομα", "phone": "6966666666"}
                                """))
                .andExpect(status().isUnauthorized());
    }
}
