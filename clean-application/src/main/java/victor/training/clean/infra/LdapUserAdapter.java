package victor.training.clean.infra;

import lombok.RequiredArgsConstructor;
import victor.training.clean.domain.model.User;
import victor.training.clean.domain.service.UserProvider;

import java.util.List;
import java.util.Optional;

/**
 * Anti-Corruption Layer: the only place that knows the LDAP API
 * and its generated DTOs, translating them into our domain {@link User}.
 */
@Adapter
@RequiredArgsConstructor
public class LdapUserAdapter implements UserProvider {
  private final LdapApi ldapApi;

  @Override
  public User findByUsername(String usernamePart) {
    List<LdapUserDto> dtoList = ldapApi.searchUsingGET(usernamePart.toUpperCase(), null, null);

    if (dtoList.size() != 1) {
      throw new IllegalArgumentException("Search for username='" + usernamePart + "' did not return a single result: " + dtoList);
    }

    return toDomain(dtoList.get(0));
  }

  private User toDomain(LdapUserDto dto) {
    String fullName = dto.getFname() + " " + dto.getLname().toUpperCase();
    return new User(
        normalizeUsername(dto.getUn()),
        fullName,
        Optional.ofNullable(dto.getWorkEmail()).map(String::toLowerCase));
  }

  private String normalizeUsername(String un) {
    return un.startsWith("s") ? "system" : un; // any system user becomes 'system'
  }
}
