package webattendance.security;

import java.util.List;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import webattendance.user.domain.UserAccount;
import webattendance.user.domain.UserCredentials;

/** Principal autenticado con identidad y vínculo laboral obtenidos de PostgreSQL. */
public final class AuthenticatedUser extends User {
    private final UserAccount account;

    AuthenticatedUser(UserCredentials credentials) {
        super(credentials.account().username(), credentials.passwordHash(), credentials.account().active(),
                true, true, true, List.of(new SimpleGrantedAuthority("ROLE_" + credentials.account().role().name())));
        account = credentials.account();
    }

    public UserAccount account() {
        return account;
    }
}
