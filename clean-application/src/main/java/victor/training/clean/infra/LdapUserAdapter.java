package victor.training.clean.infra;

import lombok.RequiredArgsConstructor;
import victor.training.clean.domain.model.User;
import victor.training.clean.domain.service.UserProvider;

import java.util.List;
import java.util.Optional;

@Adapter
@RequiredArgsConstructor
public class LdapUserAdapter implements UserProvider {
  private final LdapApi ldapApi;

  @Override
  public User findByUsername(String username) {
    List<LdapUserDto> dtoList = ldapApi.searchUsingGET(username.toUpperCase(), null, null);
    if (dtoList.size() != 1) {
      throw new IllegalArgumentException("Search for username='" + username + "' did not return a single result: " + dtoList);
    }
    return toUser(dtoList.get(0));
  }

  private User toUser(LdapUserDto dto) {
    String fullName = dto.getFname() + " " + dto.getLname().toUpperCase();
    Optional<String> workEmail = Optional.ofNullable(dto.getWorkEmail()).map(String::toLowerCase);
    return new User(normalize(dto.getUn()), fullName, workEmail);
  }

  private String normalize(String username) {
    return username.startsWith("s") ? "system" : username;
  }
}
