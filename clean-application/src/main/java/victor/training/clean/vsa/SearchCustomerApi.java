package victor.training.clean.vsa;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import victor.training.clean.vsa.SearchCustomerUseCase.CustomerSearchCriteria;
import victor.training.clean.vsa.SearchCustomerUseCase.CustomerSearchResult;

import java.util.List;

/**
 * OpenAPI documentation of {@link SearchCustomerUseCase}, kept here so the use case shows only its logic.
 * <p>
 * Every request example has a response example with the SAME name (byNameFragment ↔ byNameFragment...):
 * a mock server can pair them into request→response stubs, e.g. Microcks pairs examples by name:
 * https://microcks.io/documentation/references/artifacts/openapi-conventions/
 */
public interface SearchCustomerApi {

  @Operation(
      summary = "Search customers by part of their name, by exact email and/or by country",
      description = """
          Finds the customers that match ALL the criteria you send; criteria you leave out (or null) are not applied.

          **When to use it**
          - A user types part of a name in a search box → send `name`.
          - You know an email and want to find who owns it (e.g. *is this email already registered?*) → send `email`;
            you get `[]` or a one-element list.
          - You need the customers of one country → send `countryId`.
          - Combine them to narrow down: `name` + `countryId` = "the Popescus living in Romania".

          **When NOT to use it**
          - You already have the customer's id → call `GET /customer/{id}/vsa`, which also returns all the details.
          - You need fields other than `id` and `name` (email, country, gold status…) → search here first,
            then call `GET /customer/{id}/vsa` for each customer you need.

          **Nuances**
          - `name` matches any fragment, ignoring case: `"pop"` finds "Ion Popescu" and "Pop Maria".
          - `email` matches the whole address only, ignoring case: `"ION.POPESCU@gmail.com"` finds "ion.popescu@gmail.com",
            but `"ion.popescu"` finds nothing.
          - An empty body `{}` (all criteria null) returns EVERY customer, unpaginated: avoid it on a large database.
          - No match is not an error: the response is `200 OK` with an empty list `[]`, never `404`.
          - The order of the results is not guaranteed: sort them yourself if order matters.
          - This is a read-only search: although it is a POST (so the criteria travel in the body), it changes nothing.""")
  @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(
      mediaType = "application/json",
      examples = {
          @ExampleObject(name = "byNameFragment", summary = "Everyone whose name contains 'popescu', in any case",
              value = """
                  { "name": "popescu" }"""),
          @ExampleObject(name = "byExactEmail", summary = "Who owns this email? Finds 0 or 1 customer",
              value = """
                  { "email": "ION.POPESCU@gmail.com" }"""),
          @ExampleObject(name = "byNameInCountry", summary = "Customers whose name contains 'ion', living in country 1",
              value = """
                  { "name": "ion", "countryId": 1 }"""),
          @ExampleObject(name = "noMatch", summary = "An email nobody registered with",
              value = """
                  { "email": "nobody@example.com" }"""),
          @ExampleObject(name = "allCustomers", summary = "No filter: every customer, unpaginated (avoid on large data)",
              value = "{}")
      }))
  @ApiResponse(responseCode = "200",
      description = "The customers matching ALL the criteria, in no guaranteed order. Empty list [] if none matched.",
      content = @Content(
          mediaType = "application/json",
          array = @ArraySchema(schema = @Schema(implementation = CustomerSearchResult.class)),
          examples = {
              @ExampleObject(name = "byNameFragment", summary = "Two customers have 'popescu' in their name",
                  value = """
                      [
                        { "id": 42, "name": "Ion Popescu" },
                        { "id": 57, "name": "Maria Popescu-Ionescu" }
                      ]"""),
              @ExampleObject(name = "byExactEmail", summary = "The one owner of ion.popescu@gmail.com (case ignored)",
                  value = """
                      [
                        { "id": 42, "name": "Ion Popescu" }
                      ]"""),
              @ExampleObject(name = "byNameInCountry", summary = "Of all the customers named like 'ion', these live in country 1",
                  value = """
                      [
                        { "id": 42, "name": "Ion Popescu" },
                        { "id": 57, "name": "Maria Popescu-Ionescu" },
                        { "id": 63, "name": "Ionela Dumitrescu" }
                      ]"""),
              @ExampleObject(name = "noMatch", summary = "Nobody matched: still 200 OK, with an empty list",
                  value = "[]"),
              @ExampleObject(name = "allCustomers", summary = "Every customer in the database",
                  value = """
                      [
                        { "id": 42, "name": "Ion Popescu" },
                        { "id": 57, "name": "Maria Popescu-Ionescu" },
                        { "id": 63, "name": "Ionela Dumitrescu" },
                        { "id": 71, "name": "Marion Dupont" }
                      ]""")
          }))
  List<CustomerSearchResult> search(CustomerSearchCriteria criteria);

  String CRITERIA_DESCRIPTION = """
      Filters for the customer search. Every field is optional: leave a field out (or null) to NOT filter by it.
      The filters you send are combined with AND: a customer is returned only if it matches ALL of them.""";
  String RESULT_DESCRIPTION = "One customer that matched the criteria: just enough to show it in a result list. "
                              + "To get the full details, call GET /customer/{id}/vsa with this id.";

  // swagger-core ignores a class-level @Schema on an interface: the records carry @Schema(name, description = these constants)
  interface CriteriaDoc {
    @Schema(description = """
        Any fragment of the customer's name, case-insensitive ('ion' matches 'Ion Popescu' and 'Marion Dupont').
        Use it when you only know part of the name. Null = any name.
        An empty string "" matches every customer, like null.""",
        example = "popescu", nullable = true)
    String name();

    @Schema(description = """
        The customer's FULL email address, compared case-insensitively but otherwise EXACTLY: no partial match,
        'ion.popescu' alone finds nothing. Use it when you know the email and want that one customer. Null = any email.""",
        example = "ion.popescu@gmail.com", nullable = true)
    String email();

    @Schema(description = """
        Id of the country the customer lives in (an id from the Country list, not a name or ISO code like 'RO').
        An id that does not exist is not an error: the search just returns []. Null = any country.""",
        example = "1", nullable = true)
    Long countryId();
  }

  interface ResultDoc {
    @Schema(description = "Unique id of the customer, the key for every other customer endpoint", example = "42")
    long id();

    @Schema(description = "Full name of the customer, as registered", example = "Ion Popescu")
    String name();
  }
}
