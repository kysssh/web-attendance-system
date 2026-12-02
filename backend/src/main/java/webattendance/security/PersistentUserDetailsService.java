package webattendance.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserRepository;

@Service
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class PersistentUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    PersistentUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        String normalized;
        try {
            normalized = UserAccount.normalizeUsername(username);
        } catch (IllegalArgumentException invalid) {
            throw new UsernameNotFoundException("Cuenta no disponible.");
        }
        return users.findCredentials(normalized).map(AuthenticatedUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("Cuenta no disponible."));
    }
}
