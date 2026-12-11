package victor.training.clean.domain.model;

import jakarta.persistence.Embeddable;

import static java.util.Objects.requireNonNull;

// 💎 Value Object: an instance can only exist complete (city, street, zip all set).
// "Fully absent" = no ShippingAddress at all (Customer.shippingAddress == null),
// so a half-filled address is impossible to construct - no validation needed elsewhere.
@Embeddable
public record ShippingAddress(
    String city,
    String street,
    String zip) {
  public ShippingAddress {
    requireNonNull(city, "city");
    requireNonNull(street, "street");
    requireNonNull(zip, "zip");
  }
}
