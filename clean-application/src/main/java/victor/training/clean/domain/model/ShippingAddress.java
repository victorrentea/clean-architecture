package victor.training.clean.domain.model;

import jakarta.persistence.Embeddable;

// 💙 Value Object: small, immutable, compared by value, no identity (no @Id)
@Embeddable // its fields live in the table of the owning entity: no new table
public record ShippingAddress(
    String city,
    String street,
    String zip) {
}
