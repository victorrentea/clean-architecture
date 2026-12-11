package victor.training.clean.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ShippingAddressTest {
  @Test
  void complete() {
    assertThat(new ShippingAddress("Cluj", "Memorandumului 1", "400114").city()).isEqualTo("Cluj");
  }

  @Test
  void partialIsImpossible() {
    assertThatThrownBy(() -> new ShippingAddress("Cluj", null, null))
        .isInstanceOf(NullPointerException.class)
        .hasMessage("street");
  }

  @Test
  void absentIsNoAddressAtAll() {
    Customer customer = new Customer();
    assertThat(customer.getShippingAddress()).isNull();
  }
}
