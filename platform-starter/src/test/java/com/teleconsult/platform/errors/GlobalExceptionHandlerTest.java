package com.teleconsult.platform.errors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.teleconsult.platform.contracts.ContractSchemaValidator;
import com.teleconsult.platform.correlation.CorrelationIdFilter;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

  private final ContractSchemaValidator contracts = ContractSchemaValidator.create();
  private final MockMvc mvc =
      MockMvcBuilders.standaloneSetup(new StubController())
          .setControllerAdvice(new GlobalExceptionHandler())
          .addFilters(new CorrelationIdFilter())
          .build();

  @Test
  void transformeErreursMetierTechniqueValidationEtInattendues() throws Exception {
    MvcResult dom =
        mvc.perform(get("/domain").header(CorrelationIdFilter.HEADER_NAME, "corr-409"))
            .andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.type").value("about:blank"))
            .andExpect(jsonPath("$.title").value("Conflict"))
            .andExpect(jsonPath("$.code").value("APPT_SLOT_TAKEN"))
            .andExpect(jsonPath("$.correlationId").value("corr-409"))
            .andReturn();
    contracts.assertValid(
        "http/problem-detail.schema.json", dom.getResponse().getContentAsString());

    String tech = callJson(get("/tech"), 503, "COMMON_SERVICE_UNAVAILABLE");
    assertThat(tech).doesNotContain("postgres").doesNotContain("5432");

    String val =
        callJson(
            post("/validate").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"),
            400,
            "COMMON_VALIDATION_FAILED");
    assertThat(val).contains("\"field\":\"name\"").contains("\"message\":\"requis\"");

    String badJson =
        callJson(
            post("/validate").contentType(MediaType.APPLICATION_JSON).content("{broken"),
            400,
            "COMMON_VALIDATION_FAILED");
    assertThat(badJson).doesNotContain("Jackson").doesNotContain("Unexpected");

    MvcResult err =
        mvc.perform(get("/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("COMMON_INTERNAL_ERROR"))
            .andReturn();
    String body = err.getResponse().getContentAsString();
    contracts.assertValid("http/problem-detail.schema.json", body);
    String cid = err.getResponse().getHeader(CorrelationIdFilter.HEADER_NAME);
    assertThat(UUID.fromString(cid)).isNotNull();
    assertThat(body).contains(cid).doesNotContain("secret", "RuntimeException", "at com.");
  }

  private String callJson(
      org.springframework.test.web.servlet.RequestBuilder req, int status, String code)
      throws Exception {
    MvcResult res =
        mvc.perform(req)
            .andExpect(status().is(status))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value(code))
            .andReturn();
    String body = res.getResponse().getContentAsString();
    contracts.assertValid("http/problem-detail.schema.json", body);
    return body;
  }

  record Sample(String name) {}

  @RestController
  static class StubController {
    @InitBinder
    void init(WebDataBinder binder) {
      binder.addValidators(
          new Validator() {
            @Override
            public boolean supports(Class<?> c) {
              return Sample.class.isAssignableFrom(c);
            }

            @Override
            public void validate(Object target, Errors errors) {
              if (((Sample) target).name() == null || ((Sample) target).name().isBlank()) {
                errors.rejectValue("name", "required", "requis");
              }
            }
          });
    }

    @GetMapping("/domain")
    void domain() {
      throw new DomainException(new StubCode("APPT_SLOT_TAKEN", 409), "Créneau pris.") {};
    }

    @GetMapping("/tech")
    void tech() {
      throw new TechnicalException(
          new StubCode("COMMON_SERVICE_UNAVAILABLE", 503),
          "postgres://internal-host:5432 timeout") {};
    }

    @PostMapping("/validate")
    void validate(@Validated @RequestBody Sample s) {}

    @GetMapping("/boom")
    void boom() {
      throw new RuntimeException("secret stack detail");
    }
  }

  record StubCode(String code, int httpStatus) implements ErrorCode {}
}
