package victor.training.clean.domain.model;

import java.util.Optional;

import static java.util.Objects.requireNonNull;

/**
 * A user of our company, expressed in our own Ubiquitous Language
 * (not in the terms of any external system).
 * Immutable Value Object.
 */
public record User(
    String username,
    String fullName,
    Optional<String> workEmail) {

  public User {
    requireNonNull(username);
    requireNonNull(fullName);
    requireNonNull(workEmail);
  }

  /** "Full Name &lt;email&gt;", if the user has a work email */
  public Optional<String> emailContact() {
    return workEmail.map(email -> fullName + " <" + email + ">");
  }
}
