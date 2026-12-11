package victor.training.clean.vsa;

import com.google.common.annotations.VisibleForTesting;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static java.lang.String.join;

@RequiredArgsConstructor
@RestController
public class SearchCustomerUseCase implements SearchCustomerApi {
  // WireMock can start a mock server from this OpenAPI (/v3/api-docs) and its examples: https://docs.wiremock.io/openAPI/swagger
  private final EntityManager entityManager;

  @VisibleForTesting // only @Tests are allowed to use this
  @Schema(name = "VsaCustomerSearchCriteria", description = CRITERIA_DESCRIPTION) // ≠ name from application.dto
  record CustomerSearchCriteria(
      String name,
      String email,
      Long countryId
  ) implements SearchCustomerApi.CriteriaDoc {
  }

  @VisibleForTesting
  @Schema(name = "VsaCustomerSearchResult", description = RESULT_DESCRIPTION)
  record CustomerSearchResult(
      long id,
      String name
      // TODO also return 'email' => only this file is impacted
  ) implements SearchCustomerApi.ResultDoc {
  }

  @Override
  @PostMapping("customer/search-vsa")
  public List<CustomerSearchResult> search(@RequestBody CustomerSearchCriteria criteria) {
    String jpql = "SELECT new victor.training.clean.vsa.SearchCustomerUseCase$CustomerSearchResult(c.id, c.name)" +
                  " FROM Customer c " +
                  " WHERE ";
    List<String> jpqlParts = new ArrayList<>();
    jpqlParts.add("1=1"); // alternatives: Criteria API ± Spring Specifications or Query DSL
    Map<String, Object> params = new HashMap<>();

    if (criteria.name != null) {
      jpqlParts.add("UPPER(c.name) LIKE UPPER('%' || :name || '%')");
      params.put("name", criteria.name);
    }

    if (criteria.email != null) {
      jpqlParts.add("UPPER(c.email) = UPPER(:email)");
      params.put("email", criteria.email);
    }

    if (criteria.countryId != null) {
      jpqlParts.add("c.country.id = :countryId");
      params.put("countryId", criteria.countryId);
    }

    String whereCriteria = join(" AND ", jpqlParts);
    var query = entityManager.createQuery(jpql + whereCriteria, CustomerSearchResult.class);
    for (String paramName : params.keySet()) {
      query.setParameter(paramName, params.get(paramName));
    }
    return query.getResultList();
  }
}
