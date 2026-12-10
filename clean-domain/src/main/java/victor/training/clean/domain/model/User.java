package victor.training.clean.domain.model;

import java.util.Optional;

public record User(
    String username, 
    String fullName, 
    Optional<String> workEmail) {
  public Optional<String> emailContact() {
    return workEmail.map(email -> fullName + " <" + email + ">");
  }
}
