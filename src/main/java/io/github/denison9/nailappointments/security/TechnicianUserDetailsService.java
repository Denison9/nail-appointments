package io.github.denison9.nailappointments.security;

import io.github.denison9.nailappointments.technician.Technician;
import io.github.denison9.nailappointments.technician.TechnicianRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class TechnicianUserDetailsService implements UserDetailsService {

    private final TechnicianRepository technicianRepository;

    public TechnicianUserDetailsService(TechnicianRepository technicianRepository) {
        this.technicianRepository = technicianRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Technician technician = technicianRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Technician not found: " + username));

        return User.withUsername(technician.getUsername())
                .password(technician.getPasswordHash())
                .build();
    }
}