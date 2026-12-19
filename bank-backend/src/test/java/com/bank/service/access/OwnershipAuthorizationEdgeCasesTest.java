package com.bank.service.access;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.bank.entity.Account;
import com.bank.entity.Customer;
import com.bank.entity.Role;
import com.bank.entity.User;
import com.bank.repository.AccountRepository;
import com.bank.repository.CustomerRepository;
import com.bank.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
class OwnershipAuthorizationEdgeCasesTest {

  @Mock private UserRepository userRepository;
  @Mock private AccountRepository accountRepository;
  @Mock private CustomerRepository customerRepository;

  @InjectMocks private OwnershipAuthorizationService authorizationService;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void unauthenticatedRequestCannotResolveCurrentUser() {
    SecurityContextHolder.clearContext();

    assertThatThrownBy(authorizationService::requireCurrentUser)
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("Authentication required");
  }

  @Test
  void authenticatedPrincipalMissingFromDatabaseIsDenied() {
    authenticateAs("missing-user");
    when(userRepository.findByUsernameOrEmailIgnoreCase("missing-user"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(authorizationService::requireCurrentUser)
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("User not found");
  }

  @Test
  void authenticatedUserWithoutCustomerRoleCannotAccessOwnedAccount() {
    User userWithoutCustomerRole = new User();
    userWithoutCustomerRole.setId(22L);
    userWithoutCustomerRole.setRoles(Set.of());
    authenticateAs("staff");
    when(userRepository.findByUsernameOrEmailIgnoreCase("staff"))
        .thenReturn(Optional.of(userWithoutCustomerRole));

    assertThatThrownBy(
            () -> authorizationService.assertAccountAccess(accountOwnedBy(userWithoutCustomerRole)))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("You can only access your own accounts");
  }

  @Test
  void auditorCanAccessAnAccountOwnedByAnotherCustomer() {
    User auditor = user(2L, Role.RoleName.ROLE_AUDITOR);
    User customer = user(22L, Role.RoleName.ROLE_USER);
    authenticateAs("auditor");
    when(userRepository.findByUsernameOrEmailIgnoreCase("auditor"))
        .thenReturn(Optional.of(auditor));

    assertThatNoException()
        .isThrownBy(() -> authorizationService.assertAccountAccess(accountOwnedBy(customer)));
  }

  @Test
  void transactionAccessIsGrantedWhenAtLeastOneAccountBelongsToCurrentUser() {
    User currentUser = user(22L, Role.RoleName.ROLE_USER);
    User anotherUser = user(23L, Role.RoleName.ROLE_USER);
    authenticateAs("customer");
    when(userRepository.findByUsernameOrEmailIgnoreCase("customer"))
        .thenReturn(Optional.of(currentUser));

    assertThatNoException()
        .isThrownBy(
            () -> authorizationService.assertAnyAccountAccess(
                accountOwnedBy(anotherUser), accountOwnedBy(currentUser)));
  }

  @Test
  void transactionAccessIsDeniedWhenNoAccountBelongsToCurrentUser() {
    User currentUser = user(22L, Role.RoleName.ROLE_USER);
    User anotherUser = user(23L, Role.RoleName.ROLE_USER);
    authenticateAs("customer");
    when(userRepository.findByUsernameOrEmailIgnoreCase("customer"))
        .thenReturn(Optional.of(currentUser));

    assertThatThrownBy(
            () -> authorizationService.assertAnyAccountAccess(accountOwnedBy(anotherUser)))
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("You can only access transactions involving your own accounts");
  }

  private void authenticateAs(String username) {
    SecurityContextHolder.getContext().setAuthentication(
        UsernamePasswordAuthenticationToken.authenticated(username, "test", List.of()));
  }

  private static User user(Long id, Role.RoleName roleName) {
    User user = new User();
    user.setId(id);
    Role role = new Role();
    role.setName(roleName);
    user.setRoles(Set.of(role));
    return user;
  }

  private static Account accountOwnedBy(User user) {
    Customer customer = new Customer();
    customer.setUser(user);
    Account account = new Account();
    account.setCustomer(customer);
    return account;
  }
}
